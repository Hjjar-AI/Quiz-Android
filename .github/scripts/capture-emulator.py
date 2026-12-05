"""Capture startup/demo on an owned hosted AVD; no instrumentation suite invocation."""

import json
import os
from pathlib import Path
import re
import shlex
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET

from emulator_evidence import BUNDLE, PACKAGES, RECEIPT, origin, read_receipt, sha256

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / 'ci-output/emulator'
SERIAL = 'emulator-5554'
HIERARCHY_FILE = '/sdcard/mukhtabir-ci-window.xml'


def adb(*arguments, check=True, timeout=30):
    return subprocess.run(['adb', '-s', SERIAL, *arguments], capture_output=True,
                          timeout=timeout, check=check)


def owned_device():
    if (os.environ.get('GITHUB_ACTIONS') != 'true'
            or os.environ.get('RUNNER_ENVIRONMENT') != 'github-hosted'):
        raise RuntimeError('Refusing a local or non-hosted device')
    api = adb('shell', 'getprop', 'ro.build.version.sdk').stdout.decode().strip()
    avd = adb('emu', 'avd', 'name').stdout.decode().splitlines()
    if (adb('shell', 'getprop', 'ro.kernel.qemu').stdout.strip() != b'1'
            or api != os.environ['CI_EXPECTED_API']
            or not avd or avd[0].strip() != os.environ['CI_AVD_NAME']):
        raise RuntimeError('Owned AVD identity mismatch')
    if api == '23':
        # Android 6 has no am get-current-user. Require user 0 as the sole
        # registered and running user. splitlines handles legacy shell CRLF.
        output = adb('shell', 'pm', 'list', 'users').stdout.decode()
        lines = [line.strip() for line in output.splitlines() if line.strip()]
        if (len(lines) != 2 or lines[0] != 'Users:'
                or not re.fullmatch(r'UserInfo\{0:[^\r\n]*\}\s+running', lines[1])):
            raise RuntimeError('Android 6 requires user 0 as the sole registered running user')
    elif adb('shell', 'am', 'get-current-user').stdout.strip() != b'0':
        raise RuntimeError('Owned AVD must be running user 0')


def identity(package):
    details = adb('shell', 'dumpsys', 'package', package).stdout.decode()
    values = {}
    # The UID field is named appId on newer Android builds. User 0 was already verified.
    fields = {'userId': r'(?:userId|appId)', 'codePath': 'codePath',
              'firstInstallTime': 'firstInstallTime', 'lastUpdateTime': 'lastUpdateTime'}
    for key, expression in fields.items():
        matches = {value.strip() for value in re.findall(
            r'^[ \t]*' + expression + r'=([^\r\n]+)', details, re.M)}
        if len(matches) != 1:
            raise RuntimeError(f'Missing or ambiguous installed package identity: {key}')
        values[key] = matches.pop()
    if (not values['userId'].isdigit() or not 10000 <= int(values['userId']) < 100000
            or not values['codePath'].startswith('/data/app/')):
        raise RuntimeError('Unexpected installed identity')
    return values


def screenshot(output, name):
    data = adb('exec-out', 'screencap', '-p').stdout
    if not data.startswith(b'\x89PNG\r\n\x1a\n'):
        raise RuntimeError('Missing/invalid PNG evidence')
    (output / f'{name}.png').write_bytes(data)


def remove_remote_file(path):
    # Legacy adb shell does not reliably propagate the command's exit status.
    quoted = shlex.quote(path)
    result = adb('shell', f'rm -f {quoted} && [ ! -e {quoted} ] && echo absent')
    if result.stdout.strip() != b'absent':
        raise RuntimeError('Owned capture file removal unconfirmed')


def hierarchy():
    # Remove stale output before reading a new hierarchy from the owned AVD.
    remove_remote_file(HIERARCHY_FILE)
    adb('shell', 'uiautomator', 'dump', HIERARCHY_FILE)
    raw = adb('exec-out', 'cat', HIERARCHY_FILE).stdout
    return raw, ET.fromstring(raw)


def labels(key, source='shared'):
    found = set()
    for values in ('values', 'values-ar'):
        tree = ET.parse(ROOT / f'app/src/{source}/res/{values}/strings.xml')
        for node in tree.findall('string'):
            if node.get('name') == key:
                found.add(''.join(node.itertext()))
    return found


def wait_for(package, label_values, node_class=None):
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        try:
            raw, tree = hierarchy()
        except (ET.ParseError, subprocess.CalledProcessError):
            # The accessibility hierarchy can be unavailable while an activity starts.
            time.sleep(1)
            continue
        for node in tree.iter('node'):
            text = node.get('text', '')
            if (node.get('package') == package and text in label_values
                    and (node_class is None or node.get('class') == node_class)):
                return raw, node
        time.sleep(1)
    raise RuntimeError('Expected startup/demo content not observed; no pass claimed')


def text_bounds(node):
    match = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
    if match is None:
        raise RuntimeError('Text node has no usable bounds')
    left, top, right, bottom = map(int, match.groups())
    if right <= left or bottom <= top:
        raise RuntimeError('Text node has empty bounds')
    return left, top, right, bottom


def tap_node(node):
    left, top, right, bottom = text_bounds(node)
    adb('shell', 'input', 'tap', str((left + right) // 2), str((top + bottom) // 2))


def select_android6_font(scale):
    settings = 'com.android.settings'
    adb('shell', 'am', 'start', '-W', '-a', 'android.settings.DISPLAY_SETTINGS')
    _, row = wait_for(settings, {'Font size'})
    tap_node(row)
    option = 'Normal' if scale == 1.0 else 'Huge'
    _, choice = wait_for(settings, {option}, node_class='android.widget.CheckedTextView')
    tap_node(choice)
    wait_for(settings, {'Font size'})


def observe_font_scale(scale, report):
    legacy = report['api'] == '23'
    deadline = time.monotonic() + 15
    observations = []
    settled = 0
    while time.monotonic() < deadline:
        provider = adb('shell', 'settings', 'get', 'system', 'font_scale', check=False, timeout=5)
        value = provider.stdout.decode().strip()
        number = float(value) if re.fullmatch(r'[0-9]+(?:\.[0-9]+)?', value) else None
        observation = dict(provider=number, providerDefault=value == 'null',
                           providerExitCode=provider.returncode)
        matches = provider.returncode == 0 and (number == scale or legacy and value == 'null')
        if legacy:
            # Android 6 exposes the effective global configuration in this dump.
            # Keep only the numeric value, never the process dump itself.
            config = adb('shell', 'dumpsys', 'activity', 'processes', check=False, timeout=5)
            scales = set(re.findall(rb'^\s*mConfiguration: \{([0-9]+(?:\.[0-9]+)?)\s',
                                    config.stdout, re.M))
            effective = float(next(iter(scales))) if len(scales) == 1 else None
            observation.update(effectiveScale=effective, configurationExitCode=config.returncode)
            matches = matches and config.returncode == 0 and effective == scale
        observations.append(observation)
        settled = settled + 1 if matches else 0
        if settled == 2:
            return observations
        time.sleep(0.5)
    raise RuntimeError(f'Font scale {scale} did not settle: {observations}')


def set_font_scale(scale, report):
    if report['api'] == '23':
        # Selecting an unchanged default may skip applying it on Android 6.
        select_android6_font(1.3 if scale == 1.0 else 1.0)
        select_android6_font(scale)
        adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    else:
        adb('shell', 'settings', 'put', 'system', 'font_scale', str(scale))
    return observe_font_scale(scale, report)


def wait_for_text_geometry(package, label, evidence, normal=None):
    previous = None
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        try:
            raw, tree = hierarchy()
        except (ET.ParseError, subprocess.CalledProcessError):
            previous = None
            time.sleep(1)
            continue
        evidence.write_bytes(raw)
        matches = [node for node in tree.iter('node')
                   if node.get('package') == package and node.get('text') == label]
        if len(matches) == 1:
            left, top, right, bottom = text_bounds(matches[0])
            size = dict(width=right - left, height=bottom - top)
            enlarged = normal is None or all(size[key] * 100 >= normal[key] * 115 for key in size)
            bounds = left, top, right, bottom
            if enlarged and bounds == previous:
                return size
            previous = bounds if enlarged else None
        else:
            previous = None
        time.sleep(1)
    raise RuntimeError('Rendered demo heading did not settle at the expected size')


def process_ids(name, api):
    legacy = api == '23'
    result = adb('shell', 'ps' if legacy else 'pidof', *([] if legacy else [name]), check=False)
    if legacy:
        lines = [line.split() for line in result.stdout.decode().splitlines() if line.strip()]
        if result.returncode or not lines or 'PID' not in lines[0] or lines[0][-1] != 'NAME':
            raise RuntimeError('Android 6 process table could not be read')
        index = lines[0].index('PID')
        return [fields[index] for fields in lines[1:] if len(fields) > index
                and fields[-1].rsplit('/', 1)[-1] == name and fields[index].isdigit()]
    pids = result.stdout.decode().split()
    if result.returncode not in (0, 1) or not all(pid.isdigit() for pid in pids):
        raise RuntimeError('Process lookup failed')
    return pids


def process_command(pid):
    result = adb('exec-out', 'cat', f'/proc/{pid}/cmdline', check=False)
    return result.stdout.split(b'\0') if result.returncode == 0 else []


def application_process(package, api):
    pids = process_ids(package, api)
    if len(pids) != 1 or process_command(pids[0])[:1] != [package.encode()]:
        raise RuntimeError('Expected one identifiable release application process')
    return pids[0]


def record_report(output, report):
    checkpoint = output / 'provenance.tmp'
    checkpoint.write_text(json.dumps(report, indent=2) + '\n')
    checkpoint.replace(output / 'provenance.json')


def disable_release_api35_radios(report):
    # The telephony service alone can leave the global data preference enabled.
    commands = (
        ('cmd', 'connectivity', 'airplane-mode', 'enable'),
        ('svc', 'wifi', 'disable'),
        ('svc', 'data', 'disable'),
        ('settings', 'put', 'global', 'mobile_data', '0'),
    )
    expected = dict(airplane_mode_on='1', wifi_on='0', mobile_data='0')
    observations = report['networkObservations'] = []
    requests = report['networkDisableRequests'] = []
    started = time.monotonic()
    deadline = started + 30
    next_request = started
    settled = 0

    def shell(*arguments):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise RuntimeError('API 35 network radios did not settle within 30 seconds')
        return adb('shell', *arguments, timeout=min(5, remaining))

    while time.monotonic() < deadline:
        if time.monotonic() >= next_request:
            requests.append(round((time.monotonic() - started) * 1000))
            for command in commands:
                shell(*command)
            next_request = time.monotonic() + 5
            settled = 0
        state = {
            name: shell('settings', 'get', 'global', name).stdout.decode().strip()
            for name in expected
        }
        report['network'] = state
        observations.append(dict(elapsedMillis=round((time.monotonic() - started) * 1000), **state))
        settled = settled + 1 if state == expected else 0
        if settled == 2:
            return
        time.sleep(min(1, max(0, deadline - time.monotonic())))
    raise RuntimeError('API 35 network radios did not settle within 30 seconds')


def disable_network_radios(report):
    if report['kind'] == 'release' and report['api'] == '35':
        disable_release_api35_radios(report)
        return
    adb('shell', 'svc', 'wifi', 'disable')
    adb('shell', 'svc', 'data', 'disable')
    deadline = time.monotonic() + 15
    while True:
        report['network'] = {
            name: adb('shell', 'settings', 'get', 'global', name).stdout.decode().strip()
            for name in ('wifi_on', 'mobile_data')}
        if all(value == '0' for value in report['network'].values()):
            return
        if time.monotonic() >= deadline:
            raise RuntimeError('Network-radio disablement was not confirmed')
        time.sleep(1)


def capture(kind, demo=False):
    app = 'demo' if demo else 'main'
    package = PACKAGES[app]
    activity = '.DemoActivity' if demo else '.MainActivity'
    output = OUTPUT / app
    output.mkdir(parents=True, exist_ok=True)
    report = dict(origin(), api=os.environ['CI_EXPECTED_API'], avd=os.environ['CI_AVD_NAME'], serial=SERIAL,
                  package=package, kind=kind, phase='prepare', captures=[], cleanupErrors=[], inProgress=True)
    record_report(output, report)
    ownership_verified = False
    font_changed = False
    installed = None
    installation_started = False
    recorder = None
    recorder_log = None
    signing_workspace = None
    remote = f'/sdcard/mukhtabir-ci-{report["run"]}-{report["attempt"]}-{app}.mp4'
    try:
        owned_device()
        ownership_verified = True
        probe = adb('shell', 'pm', 'path', package, check=False)
        if probe.returncode not in (0, 1) or probe.stdout.strip() or probe.stderr.strip():
            raise RuntimeError('Existing package found; refusing replacement or data clearing')
        tools = Path(os.environ['ANDROID_HOME']) / 'build-tools/34.0.0'
        if kind == 'debug':
            apk = BUNDLE / f'{app}.apk'
            if apk.is_symlink() or sha256(apk) != read_receipt(BUNDLE / RECEIPT)[app]:
                raise RuntimeError('APK does not match the current producer receipt')
        else:
            release_dir = ROOT / 'ci-output/release-apk'
            paths = list(release_dir.glob('*.apk'))
            if len(paths) != 1:
                raise RuntimeError('Expected one inspected release APK')
            apk = paths[0]
            source_hash = sha256(apk)
            inspection = json.loads((release_dir / 'inspection.json').read_text())
            if (apk.is_symlink() or inspection['apkSha256'] != source_hash
                    or any(inspection.get(key) != value for key, value in origin().items())):
                raise RuntimeError('Inspected release provenance mismatch')
            report['unsignedSourceSha256'] = source_hash
            # This throwaway signer is used only on this fresh hosted AVD. It is
            # never exported as a production distribution or a permanent identity.
            signing_workspace = tempfile.TemporaryDirectory(prefix='mukhtabir-release-smoke-', dir=os.environ['RUNNER_TEMP'])
            work = Path(signing_workspace.name)
            work.chmod(0o700)
            key = work / 'throwaway.keystore'
            signed = work / 'release-smoke.apk'
            environment = dict(os.environ, CI_SMOKE_PASSWORD='throwaway-hosted-smoke-only')
            subprocess.run(['keytool', '-genkeypair', '-keystore', str(key), '-alias', 'smoke',
                            '-storepass:env', 'CI_SMOKE_PASSWORD', '-keypass:env', 'CI_SMOKE_PASSWORD',
                            '-keyalg', 'RSA', '-keysize', '2048', '-validity', '2', '-dname', 'CN=Mukhtabir CI smoke'],
                           env=environment, capture_output=True, check=True, timeout=60)
            key.chmod(0o600)
            subprocess.run([str(tools / 'apksigner'), 'sign', '--ks', str(key), '--ks-key-alias', 'smoke',
                            '--ks-pass', 'env:CI_SMOKE_PASSWORD', '--key-pass', 'env:CI_SMOKE_PASSWORD',
                            '--v4-signing-enabled', 'false', '--out', str(signed), str(apk)],
                           env=environment, capture_output=True, check=True, timeout=60)
            apk = signed
        report['apkSha256'] = sha256(apk)
        for executable, arguments in (
                ('aapt', ['dump', 'badging', str(apk)]),
                ('apksigner', ['verify', '--print-certs', str(apk)])):
            result = subprocess.run([str(tools / executable), *arguments], capture_output=True,
                                    text=True, check=True, timeout=30).stdout
            (output / f'apk-{executable}.txt').write_text(result)
            if executable == 'aapt' and not result.startswith(f"package: name='{package}' "):
                raise RuntimeError('Unexpected application package')
            if executable == 'aapt' and ('application-debuggable' in result) != (kind == 'debug'):
                raise RuntimeError('Unexpected packaged build type')
            if executable == 'aapt' and demo and 'android.permission.INTERNET' in result:
                raise RuntimeError('Standalone demo requests Internet permission')
        installation_started = True
        adb('install', '-t', str(apk), timeout=90)
        installed = identity(package)
        report['installation'] = installed
        installed_path = adb('shell', 'pm', 'path', package).stdout.decode().strip()
        if not installed_path.startswith('package:/data/app/') or '\n' in installed_path:
            raise RuntimeError('Unexpected installed APK path')
        copy = Path(os.environ['RUNNER_TEMP']) / 'mukhtabir-installed.apk'
        adb('pull', installed_path.removeprefix('package:'), str(copy))
        if sha256(copy) != report['apkSha256']:
            raise RuntimeError('Installed APK differs from verified artifact')
        report['installedBytesMatch'] = True
        report['phase'] = 'disable network radios'
        disable_network_radios(report)
        if demo:
            report['phase'] = 'normal font configuration'
            font_changed = True
            font = report['fontScaleEvidence'] = dict(normalScale=set_font_scale(1.0, report))
        recorder_log = (output / 'recorder.log').open('wb')
        recorder = subprocess.Popen(['adb', '-s', SERIAL, 'shell', 'screenrecord', '--size', '360x640',
                                     '--bit-rate', '1000000', '--time-limit', '45', remote],
                                    stdout=recorder_log, stderr=subprocess.STDOUT)
        report['phase'] = 'startup'
        launch = adb('shell', 'am', 'start', '-W', '-n', package + '/' + activity)
        (output / 'launch.txt').write_bytes(launch.stdout + launch.stderr)
        if demo:
            wait_for(package, labels('home_intro'))
            wait_for(package, labels('demo_launcher_name', 'demo'))
            _, heading = wait_for(package, labels('study_now_title'))
            heading_text = heading.get('text')
            font['normalBounds'] = wait_for_text_geometry(package, heading_text, output / 'demo.xml')
            screenshot(output, 'demo')
            font['normalPngSha256'] = sha256(output / 'demo.png')
            report['captures'].append('demo')
            report['phase'] = 'large font configuration'
            font['largeScale'] = set_font_scale(1.3, report)
            owned_device()
            if identity(package) != installed:
                raise RuntimeError('Installation identity changed before font-scale relaunch')
            adb('shell', 'am', 'force-stop', package)
            launch = adb('shell', 'am', 'start', '-W', '-n', package + '/' + activity)
            (output / 'launch-large-text.txt').write_bytes(launch.stdout + launch.stderr)
            font['afterRelaunch'] = observe_font_scale(1.3, report)
            font['largeBounds'] = wait_for_text_geometry(
                package, heading_text, output / 'demo-large-text.xml', font['normalBounds'])
            screenshot(output, 'demo-large-text')
            font['largePngSha256'] = sha256(output / 'demo-large-text.png')
            if font['normalPngSha256'] == font['largePngSha256']:
                raise RuntimeError('Large-text capture is identical to the normal capture')
            font['effectiveAfterRelaunch'] = True
            report['captures'].append('demo-large-text')
        else:
            raw, _ = wait_for(package, labels('launch_connect_server') | labels('server_setup_title'))
            (output / 'startup.xml').write_bytes(raw)
            screenshot(output, 'startup')
            report['captures'].append('startup')
        if kind == 'release':
            pid = application_process(package, report['api'])
            for _ in range(3):
                time.sleep(10)
                if application_process(package, report['api']) != pid:
                    raise RuntimeError('Minified release process exited or restarted during observation')
            report['releaseProcessSurvivalSeconds'] = 30
        report['phase'] = 'capture completed'
    except Exception as error:
        report['failure'] = type(error).__name__ + ': ' + str(error)
        if ownership_verified:
            try:
                owned_device()
                screenshot(output, 'failure')
                log = adb('logcat', '-d', '-t', '1500', check=False)
                (output / 'failure-logcat.txt').write_bytes(log.stdout + log.stderr)
            except Exception:
                report['cleanupErrors'].append('Failure capture unavailable')
        raise
    finally:
        if recorder is not None:
            try:
                owned_device()
                for pid in process_ids('screenrecord', report['api']):
                    command = process_command(pid)
                    if command and command[0].rsplit(b'/', 1)[-1] == b'screenrecord' and remote.encode() in command:
                        adb('shell', 'kill', '-INT', pid)
                recorder.wait(timeout=10)
                adb('pull', remote, str(output / 'launch.mp4'))
                if (output / 'launch.mp4').stat().st_size == 0:
                    raise RuntimeError('Empty recording')
                remove_remote_file(remote)
                report['recordingRetained'] = True
            except Exception:
                report['cleanupErrors'].append('Recording missing/incomplete or recorder cleanup failed')
            finally:
                if recorder.poll() is None:
                    recorder.terminate()
                    try:
                        recorder.wait(timeout=5)
                    except subprocess.TimeoutExpired:
                        recorder.kill()
                        recorder.wait(timeout=5)
        if recorder_log is not None:
            recorder_log.close()
        if installed is not None:
            try:
                owned_device()
                if identity(package) != installed:
                    raise RuntimeError('Installation identity changed; refusing cleanup')
                adb('shell', 'am', 'force-stop', package)
                if font_changed:
                    try:
                        font = report.setdefault('fontScaleEvidence', {})
                        font['restoredScale'] = set_font_scale(1.0, report)
                        font['restored'] = True
                    except Exception:
                        report['cleanupErrors'].append('Normal font configuration reset unconfirmed')
                try:
                    remove_remote_file(HIERARCHY_FILE)
                except Exception:
                    report['cleanupErrors'].append('Owned hierarchy file removal unconfirmed')
                adb('uninstall', package)
                probe = adb('shell', 'pm', 'path', package, check=False)
                if probe.returncode not in (0, 1) or probe.stdout.strip() or probe.stderr.strip():
                    raise RuntimeError('Owned package cleanup not confirmed')
                report['ownedPackageCleanup'] = 'absent'
            except Exception:
                report['cleanupErrors'].append('Owned package cleanup unconfirmed')
        elif installation_started:
            report['cleanupErrors'].append('Installation outcome/identity unconfirmed; no uninstall attempted')
        if signing_workspace is not None:
            try:
                signing_workspace.cleanup()
            except OSError:
                report['cleanupErrors'].append('Throwaway signing workspace cleanup unconfirmed')
        report['inProgress'] = False
        record_report(output, report)
        text = ('## Emulator visual capture\n\n' + f'{kind} build; API {report["api"]}; last phase: {report["phase"]}.\n'
                + f'Captured: {", ".join(report["captures"]) or "none"}. Cleanup/capture limitations: {len(report["cleanupErrors"])}.\n\n'
                'Startup/demo evidence only. No instrumentation suite, functional-regression, accessibility or human visual acceptance claim.\n'
                'Network radios were requested off; this is not packet-level network isolation proof.\n')
        (output / 'results.md').write_text(text)
        with Path(os.environ['GITHUB_STEP_SUMMARY']).open('a') as summary:
            summary.write(text)
    if report['cleanupErrors']:
        raise RuntimeError('Evidence/cleanup incomplete; inspect the retained report')


if __name__ == '__main__':
    kind = os.environ.get('CI_CAPTURE_KIND', 'debug')
    if kind not in ('debug', 'release'):
        raise RuntimeError('Unknown capture build type')
    capture(kind)
    if kind == 'debug':
        capture(kind, demo=True)
