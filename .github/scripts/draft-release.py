"""Create the explicitly selected Release from this run's signed bundle; never overwrite."""

import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys


def verified_bundle(kind):
    root = Path(f'ci-output/signed-{kind}')
    receipt_name = 'signing-info-demo.json' if kind == 'demo' else 'signing-info.json'
    package_name = 'com.mukhtabir.android.demo' if kind == 'demo' else 'com.mukhtabir.android'
    receipt = json.loads((root / receipt_name).read_text())
    if (receipt['kind'] != kind or receipt['sourceCommit'] != os.environ['GITHUB_SHA']
            or receipt['workflowRun'] != os.environ['GITHUB_RUN_ID']
            or receipt['workflowAttempt'] != os.environ['GITHUB_RUN_ATTEMPT']
            or receipt['package'] != package_name):
        raise ValueError('Signed receipt provenance mismatch')
    version = receipt['versionName']
    if not re.fullmatch(r'\d+\.\d+\.\d+(?:\.\d{8})?', version) or type(receipt['versionCode']) is not int:
        raise ValueError('Invalid version')
    files = {}
    for line in (root / 'SHA256SUMS.txt').read_text().splitlines():
        digest, name = line.split('  ', 1)
        if name in files or Path(name).name != name or not re.fullmatch(r'[a-f0-9]{64}', digest):
            raise ValueError('Invalid manifest path/hash')
        path = root / name
        if path.is_symlink() or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError('Signed bundle changed')
        files[name] = (path, digest)
    expected_assets = {receipt['apk'], receipt_name}
    if kind == 'release':
        expected_assets.add('mapping.txt')
    if not receipt['apk'].endswith('.apk') or set(files) != expected_assets:
        raise ValueError('Unexpected signed asset set')
    return receipt, files


def main(kind):
    mode = os.environ['CI_PUBLICATION_MODE']
    if mode not in ('draft', 'prerelease', 'release'):
        raise ValueError('Explicit publication mode required')
    if kind not in ('debug', 'release') or os.environ.get('GITHUB_ACTIONS') != 'true':
        raise ValueError('Hosted draft operation required')
    if os.environ['GITHUB_REF'] != 'refs/heads/' + os.environ['CI_DEFAULT_BRANCH']:
        raise ValueError('Default branch required')
    kinds = ('release',) if kind == 'release' else {
        'main': ('debug',), 'demo': ('demo',), 'both': ('debug', 'demo'),
    }[os.environ.get('CI_APPLICATION', 'main')]
    bundles = [verified_bundle(selection) for selection in kinds]
    receipt = bundles[0][0]
    files = {}
    for bundle_receipt, assets in bundles:
        if any(bundle_receipt[key] != receipt[key] for key in
               ('versionName', 'versionCode', 'certificateSha256')):
            raise ValueError('Selected bundles disagree on version or signer')
        if files.keys() & assets.keys():
            raise ValueError('Duplicate release asset name')
        files.update(assets)
    version = receipt['versionName']
    tag = (f'android-v{version}-code-{receipt["versionCode"]}' if kind == 'release'
           else f'debug-{os.environ["GITHUB_RUN_ID"]}-{os.environ["GITHUB_RUN_ATTEMPT"]}')
    repository = os.environ['GITHUB_REPOSITORY']
    source = receipt['sourceCommit']
    ref = f'refs/tags/{tag}'
    releases = f'repos/{repository}/releases?per_page=100'
    refs = f'repos/{repository}/git/matching-refs/tags/{tag}'

    # Failure while reading is never evidence that a Release or tag is absent.
    def pages(endpoint):
        response = subprocess.run(['gh', 'api', '--paginate', '--slurp', endpoint],
                                  capture_output=True, text=True, check=True, timeout=60)
        return [item for page in json.loads(response.stdout) for item in page]

    def matching_releases():
        return [item for item in pages(releases) if item['tag_name'] == tag]

    def matching_tags():
        return [item['object'] for item in pages(refs) if item['ref'] == ref]

    if matching_releases():
        raise ValueError('Release/draft already exists; preserve it')
    if matching_tags():
        raise ValueError('Tag already exists; preserve it')
    output = Path('ci-output/publication')
    output.mkdir(exist_ok=False)
    manifest = output / 'SHA256SUMS.txt'
    manifest.write_text(''.join(f'{digest}  {name}\n' for name, (_, digest) in sorted(files.items())))
    packages = ', '.join(bundle_receipt['package'] for bundle_receipt, _ in bundles)
    notes = output / 'draft-notes.md'
    notes.write_text(f'Mukhtabir {kind}: {version} (code {receipt["versionCode"]}).\n\n'
                     f'Packages: {packages}\nSource: {receipt["sourceCommit"]}\nCertificate SHA-256: {receipt["certificateSha256"]}\n\n'
                     'Review checksums, signer/update continuity and matching backend/client rollout before publishing.\n'
                     'No device, accessibility or live API acceptance is implied.\n')
    if kind == 'debug':
        with notes.open('a') as stream:
            stream.write(f'\n<!-- mukhtabir-debug-distribution:v1 run={os.environ["GITHUB_RUN_ID"]} '
                         f'attempt={os.environ["GITHUB_RUN_ATTEMPT"]} source={os.environ["GITHUB_SHA"]} -->\n')
    draft = mode == 'draft'
    prerelease = mode == 'prerelease' or (draft and kind == 'debug')
    command = ['gh', 'release', 'create', tag, *(str(path) for path, _ in files.values()), str(manifest),
               '--target', source, '--title', f'Mukhtabir {version} ({kind}, code {receipt["versionCode"]})',
               '--notes-file', str(notes)]
    command.append('--latest' if kind == 'release' and mode == 'release' else '--latest=false')
    if draft:
        command.append('--draft')
    if prerelease:
        command.append('--prerelease')
    # Read back once after creation. Ambiguous outcomes never trigger another write.
    subprocess.run(command, check=True, timeout=300)
    matches = matching_releases()
    if len(matches) != 1 or matches[0]['draft'] is not draft or matches[0]['prerelease'] is not prerelease:
        raise ValueError('Release identity or state unconfirmed')
    release = matches[0]
    tags = matching_tags()
    if tags or not draft:
        if len(tags) != 1 or tags[0]['type'] != 'commit' or tags[0]['sha'] != source:
            raise ValueError('Release tag does not point directly to the selected source')
    elif release['target_commitish'] != source:
        raise ValueError('Draft target does not match the selected source')

    expected = {name: f'sha256:{digest}' for name, (_, digest) in files.items()}
    expected[manifest.name] = 'sha256:' + hashlib.sha256(manifest.read_bytes()).hexdigest()
    assets = pages(f'repos/{repository}/releases/{release["id"]}/assets?per_page=100')
    uploaded = {asset['name']: asset.get('digest') for asset in assets if asset['state'] == 'uploaded'}
    if len(uploaded) != len(assets) or uploaded != expected:
        raise ValueError('Uploaded asset names or digests differ from the signed bundle')
    with Path(os.environ['GITHUB_STEP_SUMMARY']).open('a') as summary:
        summary.write(f'Verified {mode} `{tag}` at `{source}` and {len(expected)} uploaded asset digests.\n')


if __name__ == '__main__':
    try:
        main(sys.argv[1])
    except Exception:
        sys.exit('Release publication unconfirmed; inspect GitHub before any retry. No automatic replay or overwrite.')
