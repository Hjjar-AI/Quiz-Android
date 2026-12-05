"""Produce and verify the APK receipt and summarize workflow 07 captures."""

import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

OUTPUT = Path('ci-output')
BUNDLE = OUTPUT / 'emulator-apks'
RECEIPT = 'apk-receipt.json'
PACKAGES = {'main': 'com.mukhtabir.android', 'demo': 'com.mukhtabir.android.demo'}
APIS = ('23', '25', '26', '29', '34', '35')
API_SELECTIONS = {'both': ('29', '35'), 'all': APIS, **{api: (api,) for api in APIS}}
DEVICE_CHECKS = {
    'main': ('arabic-startup', 'english-startup', 'setup-rotation', 'keyboard-validation', 'large-text'),
    'demo': ('arabic-rtl-navigation', 'english-ltr-navigation', 'settings-rotation', 'co-installation'),
}


def origin():
    return dict(sourceCommit=os.environ['GITHUB_SHA'], run=os.environ['GITHUB_RUN_ID'],
                attempt=os.environ['GITHUB_RUN_ATTEMPT'])


def sha256(path):
    with path.open('rb') as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
        return digest.hexdigest()


def prepare():
    BUNDLE.mkdir()
    hashes = {}
    for app, operation in (('main', 'debug-apk'), ('demo', 'demo-apk')):
        directory = OUTPUT / operation
        apks = list(directory.glob('*.apk'))
        if len(apks) != 1 or not apks[0].is_file() or apks[0].is_symlink():
            raise ValueError(f'Expected one fresh {app} APK')
        apk = apks[0]
        digest = sha256(apk)
        if (directory / 'SHA256SUMS.txt').read_text().splitlines() != [f'{digest}  {apk.name}']:
            raise ValueError(f'{app} APK disagrees with the build checksum')
        shutil.copyfile(apk, BUNDLE / f'{app}.apk')
        hashes[app] = digest
    (BUNDLE / RECEIPT).write_text(json.dumps(dict(origin(), apks=hashes), indent=2) + '\n')


def read_receipt(path):
    receipt = json.loads(path.read_text())
    if any(receipt.get(key) != value for key, value in origin().items()):
        raise ValueError('APK receipt origin mismatch')
    hashes = receipt['apks']
    if (not isinstance(hashes, dict) or set(hashes) != set(PACKAGES)
            or any(not isinstance(digest, str) or not re.fullmatch('[0-9a-f]{64}', digest)
                   for digest in hashes.values())):
        raise ValueError('Unexpected APK inventory or checksum')
    return hashes


def verify():
    hashes = read_receipt(BUNDLE / RECEIPT)
    if {path.name for path in BUNDLE.iterdir()} != {RECEIPT, 'main.apk', 'demo.apk'}:
        raise ValueError('Unexpected emulator APK bundle contents')
    for app, digest in hashes.items():
        path = BUNDLE / f'{app}.apk'
        if path.is_symlink() or sha256(path) != digest:
            raise ValueError(f'{app} APK hash mismatch')
    return hashes


def download(name, directory):
    context = origin()
    suffix = '-'.join(context[key] for key in ('run', 'attempt', 'sourceCommit'))
    subprocess.run(['gh', 'run', 'download', context['run'], '--name', f'{name}-{suffix}',
                    '--dir', str(directory)], check=True, timeout=60)


def report_status(report, api, app, digest, checks):
    if (any(report.get(key) != value for key, value in origin().items())
            or report.get('api') != api or report.get('package') != PACKAGES[app]
            or report.get('kind') != 'debug' or report.get('serial') != 'emulator-5554'
            or report.get('avd') != f'mukhtabir-ci-api{api}'):
        return 'Capture origin or identity mismatch'
    if digest is None or report.get('apkSha256') != digest:
        return 'APK receipt missing or hash mismatch'
    if report.get('inProgress') is not False or report.get('phase') != 'capture completed' or 'failure' in report:
        return 'Capture failed or did not finish'
    if report.get('cleanupErrors') != [] or report.get('ownedPackageCleanup') != 'absent':
        return 'Cleanup unconfirmed'
    network = report.get('network', {})
    if (any(network.get(name) != '0' for name in ('wifi_on', 'mobile_data'))
            or (api in ('25', '26') and report.get('radioSetupShellRestored') is not True)):
        return 'Radio setup or shell restoration unconfirmed'
    captures = ['startup'] if app == 'main' else ['demo', 'demo-large-text']
    if (report.get('captures') != captures or report.get('installedBytesMatch') is not True
            or report.get('recordingRetained') is not True):
        return 'Capture or installed-byte evidence incomplete'
    if app == 'demo':
        font = report.get('fontScaleEvidence', {})
        normal, large = font.get('normalBounds', {}), font.get('largeBounds', {})
        pngs = [font.get('normalPngSha256', ''), font.get('largePngSha256', '')]
        if (normal.keys() != {'width', 'height'} or large.keys() != normal.keys()
                or not all(type(normal[key]) is int and type(large[key]) is int
                           and normal[key] > 0 and large[key] * 100 >= normal[key] * 115 for key in normal)
                or not all(isinstance(png, str) and re.fullmatch('[0-9a-f]{64}', png) for png in pngs)
                or pngs[0] == pngs[1] or font.get('effectiveAfterRelaunch') is not True
                or font.get('restored') is not True):
            return 'Rendered large-text or restoration evidence incomplete'
    if checks == 'device' and report.get('deviceChecks') != list(DEVICE_CHECKS[app]):
        return 'Device checks missing or incomplete'
    return 'Passed'


def summarize():
    output = OUTPUT / 'emulator-summary'
    output.mkdir(parents=True, exist_ok=False)
    context = origin()
    upstream = {job: os.environ[f'CI_{job.upper()}_RESULT'] for job in ('build', 'emulator')}
    apis = API_SELECTIONS[os.environ['CI_API_SELECTION']]
    checks = os.environ.get('CI_EMULATOR_CHECKS', 'capture')
    if checks not in ('capture', 'device'):
        raise ValueError('Unexpected emulator check selection')
    expected_errors = (OSError, ValueError, KeyError, TypeError, AttributeError, subprocess.SubprocessError)
    errors = []
    hashes = {}
    try:
        directory = output / 'producer'
        download('emulator-receipt', directory)
        hashes = read_receipt(directory / RECEIPT)
    except expected_errors:
        errors.append('Producer receipt missing, invalid or from another attempt.')
    rows = []
    for api in apis:
        directory = output / f'api{api}'
        try:
            download(f'emulator-diagnostics-api{api}', directory)
        except expected_errors:
            errors.append(f'API {api} diagnostics could not be retrieved.')
        paths = set(directory.rglob('provenance.json'))
        expected = {directory / app / 'provenance.json' for app in PACKAGES}
        if paths - expected:
            errors.append(f'API {api} has unexpected or duplicate capture reports.')
        for app in PACKAGES:
            try:
                report = json.loads((directory / app / 'provenance.json').read_text())
                status = report_status(report, api, app, hashes.get(app), checks)
            except FileNotFoundError:
                status = 'Missing capture report'
            except expected_errors:
                status = 'Unreadable or invalid capture report'
            rows.append(dict(api=api, app=app, status=status))
    passed = not errors and all(result == 'success' for result in upstream.values()) and all(
        row['status'] == 'Passed' for row in rows)
    result = dict(context, passed=passed, upstream=upstream, errors=errors, captures=rows, checks=checks)
    (output / 'results.json').write_text(json.dumps(result, indent=2) + '\n')
    verdict = 'Passed' if passed else 'Incomplete or failed'
    lines = ['## Workflow 07 emulator evidence', '',
             f'{verdict} · source `{context["sourceCommit"]}` · run {context["run"]} attempt {context["attempt"]}', '',
             f'Build: {upstream["build"]}. Emulator matrix: {upstream["emulator"]}.', '',
             '| API | App | Evidence |', '| --- | --- | --- |']
    lines.extend(f'| {row["api"]} | {row["app"]} | {row["status"]} |' for row in rows)
    lines.extend(['', *(f'- {error}' for error in errors), '',
                  'Scope: startup, offline demo and rendered large-text capture.'])
    if checks == 'device':
        lines.append('Device checks cover app languages, demo navigation mirroring and Library, main keyboard and validation, '
                     'rotation and co-installation. TalkBack traversal and live server behavior require separate evidence.')
    if not passed:
        lines.extend(['', 'Inspect the diagnostics before a fresh dispatch. Previous attempts cannot supply evidence.'])
    text = '\n'.join(lines) + '\n'
    (output / 'results.md').write_text(text)
    with Path(os.environ['GITHUB_STEP_SUMMARY']).open('a') as summary:
        summary.write(text)
    return 0 if passed else 1


if __name__ == '__main__':
    operation = sys.argv[1]
    if operation == 'verify':
        verify()
    else:
        sys.exit({'prepare': prepare, 'summarize': summarize}[operation]())
