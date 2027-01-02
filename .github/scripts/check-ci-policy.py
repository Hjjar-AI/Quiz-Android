"""Source-only checks of manual hosted workflow safeguards; no workflow execution."""

from pathlib import Path
import re
import sys

from ci_yaml import load_yaml

ROOT = Path(__file__).resolve().parents[2]
PIN = re.compile(r'[\w.-]+/[\w.-]+(?:/[\w./-]+)?@[0-9a-f]{40}')
PUBLIC = '${{ github.event.repository.private == false }}'
CONFIRMED = "${{ inputs.confirm && github.event.repository.private == false && github.ref == format('refs/heads/{0}', github.event.repository.default_branch) }}"
VERIFICATION_CONFIRMED = (
    "${{ inputs.confirm && github.event.repository.private == false && "
    "(github.ref == format('refs/heads/{0}', github.event.repository.default_branch) || "
    "((github.ref == 'refs/heads/review/android-preferences' || github.ref == 'refs/heads/review/android-demo-parity') && "
    "(inputs.operation == 'compile-debug' || inputs.operation == 'jvm'))) }}"
)
DEBUG_APK_FILES = {'android.yml', 'sign-debug.yml'}
DEBUG_MATRIX = {
    'kind': """${{ fromJSON(inputs.application == 'both' && '["debug","demo"]' || inputs.application == 'main' && '["debug"]' || inputs.application == 'demo' && '["demo"]' || 'invalid-application') }}""",
}
CAPTURE_APIS = ['23', '25', '26', '29', '34', '35']
EMULATOR_MATRIX = {
    'api': """${{ fromJSON(inputs.api == 'both' && '[29,35]' || inputs.api == 'all' && '[23,25,26,29,34,35]' || """
           + ' || '.join(f"inputs.api == '{api}' && '[{api}]'" for api in CAPTURE_APIS)
           + """ || 'invalid-api-selection') }}""",
}
RELEASE_MATRIX = {
    'api': """${{ fromJSON(inputs.api == 'both' && '[23,35]' || inputs.api == '23' && '[23]' || inputs.api == '35' && '[35]' || 'invalid-api-selection') }}""",
}
VERIFICATION_MATRIX = {
    'operation': ' '.join((
        """${{ fromJSON(inputs.operation == 'all' && '["compile-debug","compile-release","jvm"]'""",
        """|| inputs.operation == 'compile-debug' && '["compile-debug"]'""",
        """|| inputs.operation == 'compile-release' && '["compile-release"]'""",
        """|| inputs.operation == 'jvm-coverage' && '["jvm-coverage"]'""",
        """|| inputs.operation == 'jvm' && '["jvm"]' || 'invalid-operation') }}""",
    )),
}
READ_ARTIFACTS = {'contents': 'read', 'actions': 'read'}
SIGNING_FILES = {'sign-debug.yml', 'sign-release.yml'}
INDEPENDENT_ANDROID_WORKFLOWS = {'verification.yml', 'emulator.yml'}
WORKFLOW_REF_CONCURRENCY = '${{ github.workflow }}-${{ github.ref }}'
ANDROID_BUILD_CONCURRENCY = 'mukhtabir-hosted-android'
ROBOLECTRIC_CACHE_PATH = '${{ runner.temp }}/mukhtabir-hosted/robolectric'
ROBOLECTRIC_CACHE_KEY = "mukhtabir-robolectric-v1-${{ hashFiles('.github/robolectric-runtimes.sha512') }}"
ROBOLECTRIC_JVM_ONLY = "${{ inputs.dependency-scope == 'jvm' }}"
DEPENDENCY_CACHE_PREFIX = 'mukhtabir-dependencies-v2-${{ runner.os }}-${{ runner.arch }}-${{ inputs.dependency-scope }}--'
DEPENDENCY_CACHE_HASH = (
    "hashFiles('settings.gradle.kts', 'build.gradle.kts', 'gradle.properties', "
    "'gradle/wrapper/gradle-wrapper.properties', 'app/build.gradle.kts', "
    "'app/src/shared/build.gradle.kts', 'app/src/demo/build.gradle.kts', '.github/*.init.gradle')"
)
LINT_CACHE_SEED = (
    "${{ inputs.dependency-scope == 'lint' && format('mukhtabir-dependencies-v2-{0}-{1}-release-check--{2}', "
    "runner.os, runner.arch, " + DEPENDENCY_CACHE_HASH + ") || '' }}"
)
DEPENDENCY_SCOPES = {
    'android.yml': 'unsigned-debug',
    'build-tooling.yml': 'build-tooling',
    'dependencies.yml': 'dependency-inventory',
    'emulator.yml': 'emulator-debug',
    'quality.yml': 'lint',
    'release.yml': 'release-check',
    'security.yml': 'codeql-java',
    'sign-debug.yml': 'sign-debug-${{ matrix.kind }}',
    'sign-release.yml': 'sign-release',
    'verification.yml': "${{ matrix.operation == 'jvm-coverage' && 'jvm' || matrix.operation }}",
}
PUBLICATION_CONFIRMED = CONFIRMED[:-3] + " && inputs.publication != 'artifact' }}"


def main():
    errors = []
    def need(value, message):
        if not value:
            errors.append(message)

    def steps(items, context, stack=()):
        need(isinstance(items, list) and bool(items), f'{context}: steps required')
        for step in items:
            need(all(re.fullmatch(r'[A-Za-z_][A-Za-z0-9_]*', name) for name in step.get('env', {})),
                 f'{context}: literal valid shell environment names required')
            for variable, value in step.get('env', {}).items():
                if isinstance(value, str) and 'secrets.' in value:
                    need(context in {'sign-debug.yml/sign', 'sign-release.yml/sign'}
                         and variable.startswith('MUKHTABIR_SIGN_')
                         and step.get('run', '').startswith('python3 .github/scripts/sign-apk.py '),
                         f'{context}: secrets restricted to isolated signing step')
            if 'run' in step:
                need('${{' not in step['run'], f'{context}: pass expressions through env')
                continue
            action = step['uses']
            inputs = step.get('with', {})
            if action.startswith('./'):
                directory = (ROOT / action).resolve()
                need(directory.is_relative_to(ROOT / '.github/actions') and directory not in stack,
                     f'{context}: local action path/recursion')
                if not directory.is_relative_to(ROOT / '.github/actions') or directory in stack:
                    continue
                if action == './.github/actions/setup-android':
                    expected_scope = DEPENDENCY_SCOPES.get(context.split('/', 1)[0])
                    need(expected_scope is not None and inputs.get('dependency-scope') == expected_scope,
                         f'{context}: explicit operation-specific dependency cache scope required')
                local = load_yaml(directory / 'action.yml')
                need(local['runs']['using'] == 'composite', f'{context}: composite action required')
                steps(local['runs']['steps'], action, (*stack, directory))
                continue
            need(PIN.fullmatch(action), f'{context}: full commit action pin required')
            name = action.split('@')[0]
            if name == 'actions/checkout':
                need(inputs.get('persist-credentials') is False, f'{context}: persisted credentials prohibited')
            if name == 'actions/upload-artifact':
                need(type(inputs.get('retention-days')) is int and inputs['retention-days'] == 1,
                     f'{context}: one-day retention required')
            if name == 'gradle/actions/setup-gradle':
                need(inputs.get('cache-provider') == 'external' and inputs.get('validate-wrappers') is True,
                     f'{context}: separate caches and wrapper validation required')
            if name in {'actions/cache', 'actions/cache/save'}:
                need(context == './.github/actions/setup-android' and step.get('if', '').startswith(
                     '${{ github.ref_name == github.event.repository.default_branch'),
                     f'{context}: writes restricted to default branch Android setup')
            if name in {'actions/cache', 'actions/cache/restore', 'actions/cache/save'}:
                paths = set(inputs.get('path', '').splitlines())
                wrapper_paths = {'~/.gradle/wrapper/dists'}
                dependency_paths = {'~/.gradle/caches/modules-2/files-2.1', '~/.gradle/caches/modules-2/metadata-2.*'}
                key = inputs.get('key', '')
                if paths == {ROBOLECTRIC_CACHE_PATH}:
                    restore = (name == 'actions/cache/restore' and step.get('id') == 'restore-robolectric'
                               and step.get('if') == ROBOLECTRIC_JVM_ONLY and key == ROBOLECTRIC_CACHE_KEY)
                    save = (name == 'actions/cache/save' and key == '${{ steps.restore-robolectric.outputs.cache-primary-key }}'
                            and step.get('if') == '${{ github.ref_name == github.event.repository.default_branch'
                            " && inputs.dependency-scope == 'jvm' && steps.restore-robolectric.outputs.cache-hit != 'true' }}")
                    need(context == './.github/actions/setup-android' and (restore or save) and not inputs.get('restore-keys'),
                         f'{context}: Robolectric cache must use the exact JVM checksum key')
                    continue
                restore_keys = [DEPENDENCY_CACHE_PREFIX]
                if name == 'actions/cache' and paths == dependency_paths:
                    restore_keys.insert(0, LINT_CACHE_SEED)
                need(paths in (wrapper_paths, dependency_paths)
                     and (paths != wrapper_paths or key.startswith('mukhtabir-wrapper-v1-')
                          or key == '${{ steps.restore-wrapper.outputs.cache-primary-key }}')
                     and (paths != dependency_paths or (
                         key == DEPENDENCY_CACHE_PREFIX + '${{ ' + DEPENDENCY_CACHE_HASH + ' }}'
                         and inputs.get('restore-keys', '').splitlines() == restore_keys
                     )),
                     f'{context}: wrapper and dependency cache paths must stay separate and scoped')

    paths = sorted((ROOT / '.github/workflows').glob('*.yml'))
    numbers = [load_yaml(path)['name'].split(' ', 1)[0] for path in paths]
    need(sorted(numbers) == [f'{number:02d}' for number in range(16)],
         'Workflow inventory must account for 00 and every reference workflow 01-15 exactly once')
    for path in paths:
        data = load_yaml(path)
        name = path.name
        need(set(data['on']) == {'workflow_dispatch'}, f'{name}: only manual dispatch allowed')
        need(data['permissions'] == {'contents': 'read'}, f'{name}: read-only workflow token required')
        concurrency = data['concurrency']
        need(concurrency['cancel-in-progress'] is False, f'{name}: non-cancelling concurrency required')
        queues_android = concurrency['group'] == ANDROID_BUILD_CONCURRENCY or name in INDEPENDENT_ANDROID_WORKFLOWS
        need(concurrency.get('queue') == 'max' if queues_android else 'queue' not in concurrency,
             f'{name}: max queue required on Android build groups only')
        if name in INDEPENDENT_ANDROID_WORKFLOWS:
            need(data['concurrency']['group'] == WORKFLOW_REF_CONCURRENCY,
                 f'{name}: same-workflow/ref runs must serialize independently')
        if name != 'repository.yml':
            confirm = data['on']['workflow_dispatch']['inputs']['confirm']
            need(confirm['type'] == 'boolean' and confirm['default'] is False,
                 f'{name}: explicit opt-in default false required')
        if name in DEBUG_APK_FILES:
            choice = data['on']['workflow_dispatch']['inputs']['application']
            need(choice['type'] == 'choice' and choice['options'] == ['main', 'demo', 'both']
                 and choice['default'] == 'main',
                 f'{name}: explicit main/demo/both selection with main default required')
        if name in {'emulator.yml', 'release.yml'}:
            choice = data['on']['workflow_dispatch']['inputs']['api']
            options, default = (['both', 'all', *CAPTURE_APIS], 'both') if name == 'emulator.yml' else (
                ['35', '23', 'both'], '35')
            need(choice['type'] == 'choice' and choice['options'] == options and choice['default'] == default,
                 f'{name}: explicit API choices and default required')
        if name == 'emulator.yml':
            checks = data['on']['workflow_dispatch']['inputs']['checks']
            need(checks['type'] == 'choice' and checks['options'] == ['capture', 'device']
                 and checks['default'] == 'capture', f'{name}: device checks require explicit selection')
            need(set(data['jobs']) == {'build', 'emulator', 'summary'},
                 f'{name}: expected APK producer, emulator consumers and verdict')
        if name == 'verification.yml':
            choice = data['on']['workflow_dispatch']['inputs']['operation']
            need(choice['type'] == 'choice' and choice['default'] == 'compile-debug'
                 and choice['options'] == ['compile-debug', 'compile-release', 'jvm', 'jvm-coverage', 'all']
                 and set(data['jobs']) == {'check'},
                 f'{name}: explicit standalone or combined operations required')
        for job_id, job in data['jobs'].items():
            job_concurrency = job.get('concurrency')
            need(not isinstance(job_concurrency, dict) or 'queue' not in job_concurrency,
                 f'{name}/{job_id}: queue is managed at workflow scope')
            dependencies = job.get('needs', [])
            dependencies = [dependencies] if isinstance(dependencies, str) else dependencies
            need(all(dependency in data['jobs'] for dependency in dependencies),
                 f'{name}/{job_id}: unresolved job dependency')
            guard = PUBLIC if name == 'repository.yml' else CONFIRMED
            if name == 'verification.yml':
                guard = VERIFICATION_CONFIRMED
            if name in SIGNING_FILES and job_id == 'publish':
                guard = PUBLICATION_CONFIRMED
            if name == 'emulator.yml' and job_id == 'summary':
                guard = CONFIRMED.replace('inputs.confirm', '!cancelled() && inputs.confirm')
            need(job['if'] == guard,
                 f'{name}: public repository, confirmation and approved ref guard required')
            need(job['runs-on'] == 'ubuntu-24.04', f'{name}: standard Ubuntu runner required')
            need(type(job['timeout-minutes']) is int and 0 < job['timeout-minutes'] <= 60,
                 f'{name}: bounded timeout required')
            artifact_reader = (name == 'emulator.yml' and job_id in {'emulator', 'summary'}
                               or name == 'release.yml' and job_id == 'startup')
            if artifact_reader:
                need(job.get('permissions') == READ_ARTIFACTS,
                     f'{name}/{job_id}: read-only artifact access required')
            if 'permissions' in job:
                allowed = name == 'security.yml' and job['permissions'] == {'contents': 'read', 'security-events': 'write'}
                if name in SIGNING_FILES:
                    allowed = ((job_id == 'sign' and job['permissions'] == {'contents': 'read', 'actions': 'read'})
                               or (job_id == 'publish' and job['permissions'] == {'contents': 'write', 'actions': 'read'}))
                if name == 'cleanup-evidence.yml':
                    allowed = job_id == 'cleanup' and job['permissions'] == {'contents': 'read', 'actions': 'write'}
                if name == 'cleanup-debug.yml':
                    allowed = job_id == 'cleanup' and job['permissions'] == {'contents': 'write'}
                if artifact_reader:
                    allowed = job['permissions'] == READ_ARTIFACTS
                need(allowed,
                     f'{name}: unexpected job permissions')
            if name in SIGNING_FILES and job_id == 'sign':
                need(job.get('environment') == name.removeprefix('sign-').removesuffix('.yml') + '-signing',
                     f'{name}: dedicated signing environment required')
                need(job.get('needs') == 'build' and not any(
                    step.get('uses') == './.github/actions/setup-android' for step in job['steps']),
                     f'{name}: signing isolated from build and Gradle caches')
            if name in SIGNING_FILES and job_id == 'publish':
                need(job.get('needs') == 'sign', f'{name}: publication requires verified signing')
                publication = data['on']['workflow_dispatch']['inputs']['publication']
                need(publication['default'] == 'artifact'
                     and publication['options'] == ['artifact', 'draft', 'prerelease', 'release'],
                     f'{name}: explicit publication choices with artifact default required')
            matrix = None
            if name in DEBUG_APK_FILES and job_id != 'publish':
                matrix = DEBUG_MATRIX
            if name == 'emulator.yml' and job_id == 'emulator':
                matrix = EMULATOR_MATRIX
            if name == 'release.yml' and job_id == 'startup':
                matrix = RELEASE_MATRIX
            if name == 'verification.yml':
                matrix = VERIFICATION_MATRIX
            if matrix:
                strategy = job.get('strategy', {})
                max_parallel = 2 if name in INDEPENDENT_ANDROID_WORKFLOWS else 1
                need(strategy.get('max-parallel') == max_parallel and strategy.get('fail-fast') is False
                     and strategy.get('matrix') == matrix,
                     f'{name}/{job_id}: explicit selection and max-parallel={max_parallel} required')
            if name == 'emulator.yml' and job_id in {'emulator', 'summary'}:
                need(not any(step.get('uses') == './.github/actions/setup-android' for step in job['steps']),
                     f'{name}/{job_id}: APK consumers and verdict must not set up Gradle')
                if job_id == 'summary':
                    need(dependencies == ['build', 'emulator'] and any(
                        step.get('run') == 'python3 .github/scripts/emulator_evidence.py summarize'
                        and step.get('env', {}).get('CI_EMULATOR_CHECKS') == '${{ inputs.checks }}'
                        for step in job['steps']), f'{name}: final verdict must observe both upstream jobs')
                else:
                    runners = [step for step in job['steps']
                               if step.get('uses', '').startswith('reactivecircus/android-emulator-runner@')]
                    need(dependencies == ['build'] and len(runners) == 1
                         and runners[0].get('with', {}).get('emulator-port') == 5554
                         and runners[0].get('with', {}).get('api-level') == '${{ matrix.api }}'
                         and runners[0].get('with', {}).get('target') == 'default'
                         and runners[0].get('env', {}).get('CI_EMULATOR_CHECKS') == '${{ inputs.checks }}'
                         and runners[0].get('with', {}).get('script') == 'python3 .github/scripts/capture-emulator.py'
                         and any('python3 .github/scripts/emulator_evidence.py verify' in step.get('run', '')
                                 for step in job['steps'][:job['steps'].index(runners[0])]),
                         f'{name}: verify producer APKs before capture on an owned fixed-port AOSP emulator')
            if name == 'verification.yml':
                need(any(step.get('env', {}).get('CI_OPERATION') == '${{ matrix.operation }}'
                         and step.get('run') == 'python3 .github/scripts/hosted-android.py "$CI_OPERATION"'
                         for step in job['steps']), f'{name}: each job must run only its selected operation')
            if name == 'cleanup-evidence.yml':
                inputs = data['on']['workflow_dispatch']['inputs']
                need(inputs['dry_run']['type'] == 'boolean' and inputs['dry_run']['default'] is True
                     and inputs['older_than_days']['default'] == 7
                     and inputs['scope']['options'] == ['all-workflows', 'emulator'],
                     f'{name}: preview/retention/scope defaults required')
                need(job['steps'][0].get('with', {}).get('ref') == '${{ github.event.repository.default_branch }}'
                     and data['concurrency']['group'] == 'cleanup-ci-evidence',
                     f'{name}: trusted default-branch tooling and cleanup serialization required')
            if name == 'cleanup-debug.yml':
                inputs = data['on']['workflow_dispatch']['inputs']
                need(inputs['preview']['default'] is True and inputs['keep']['default'] >= 5
                     and inputs['older_than_days']['default'] == 30,
                     f'{name}: conservative preview/retention defaults required')
                need(data['concurrency']['group'] == 'mukhtabir-hosted-android'
                     and job['steps'][0]['with'].get('ref') == '${{ github.event.repository.default_branch }}',
                     f'{name}: serialize delivery/cleanup and use trusted default-branch tooling')
            if name == 'release.yml' and job_id == 'startup':
                runners = [step for step in job['steps'] if step.get('uses', '').startswith('reactivecircus/android-emulator-runner@')]
                need(job.get('needs') == 'check' and len(runners) == 1
                     and runners[0].get('env', {}).get('CI_CAPTURE_KIND') == 'release'
                     and runners[0].get('with', {}).get('api-level') == '${{ matrix.api }}'
                     and runners[0].get('with', {}).get('emulator-port') == 5554,
                     f'{name}: inspected-release dependency and owned release AVD required')
            if name not in INDEPENDENT_ANDROID_WORKFLOWS and any(
                    step.get('uses') == './.github/actions/setup-android' for step in job['steps']):
                need(data['concurrency']['group'] == 'mukhtabir-hosted-android',
                     f'{name}: retain the shared hosted Android concurrency group')
            steps(job['steps'], f'{name}/{job_id}')
    for error in errors:
        print(error)
    print(f'Workflow policy: {len(paths)} manual workflows reviewed; {len(errors)} problems. Source checks only.')
    return 1 if errors else 0


if __name__ == '__main__':
    sys.exit(main())
