"""Capture startup and run optional UI checks on an owned hosted AVD."""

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
CONSOLE_RECORDING_SECONDS = 20


def adb(*arguments, check=True, timeout=30):
    return subprocess.run(['adb', '-s', SERIAL, *arguments], capture_output=True,
                          timeout=timeout, check=check)


def require_hosted_device():
    if (os.environ.get('GITHUB_ACTIONS') != 'true'
            or os.environ.get('RUNNER_ENVIRONMENT') != 'github-hosted'):
        raise RuntimeError('Refusing a local or non-hosted device')


def owned_device(*, timeout=30):
    require_hosted_device()
    api = adb('shell', 'getprop', 'ro.build.version.sdk', timeout=timeout).stdout.decode().strip()
    avd = adb('emu', 'avd', 'name', timeout=timeout).stdout.decode().splitlines()
    if (adb('shell', 'getprop', 'ro.kernel.qemu', timeout=timeout).stdout.strip() != b'1'
            or api != os.environ['CI_EXPECTED_API']
            or not avd or avd[0].strip() != os.environ['CI_AVD_NAME']):
        raise RuntimeError('Owned AVD identity mismatch')
    if api == '23':
        # Android 6 has no am get-current-user. Require user 0 as the sole
        # registered and running user. splitlines handles legacy shell CRLF.
        output = adb('shell', 'pm', 'list', 'users', timeout=timeout).stdout.decode()
        lines = [line.strip() for line in output.splitlines() if line.strip()]
        if (len(lines) != 2 or lines[0] != 'Users:'
                or not re.fullmatch(r'UserInfo\{0:[^\r\n]*\}\s+running', lines[1])):
            raise RuntimeError('Android 6 requires user 0 as the sole registered running user')
    elif adb('shell', 'am', 'get-current-user', timeout=timeout).stdout.strip() != b'0':
        raise RuntimeError('Owned AVD must be running user 0')


def wait_for_api35_transport():
    require_hosted_device()
    # The first boot-complete response can precede a brief adbd disconnect.
    deadline = time.monotonic() + 30
    ready = 0
    while time.monotonic() < deadline:
        try:
            probe = adb('shell', 'getprop', 'sys.boot_completed', check=False, timeout=3)
            ready = ready + 1 if probe.returncode == 0 and probe.stdout.strip() == b'1' else 0
            if ready == 3:
                owned_device(timeout=3)
                return
        except subprocess.TimeoutExpired:
            ready = 0
        except subprocess.CalledProcessError as error:
            if not adb_transport_interrupted(error):
                raise
            ready = 0
        time.sleep(2)
    raise RuntimeError('API 35 ADB transport did not settle after boot or reconnect')


def adb_transport_interrupted(error):
    diagnostic = (error.stderr or b'').lower()
    return any(message in diagnostic for message in (
        b'device offline', f"device '{SERIAL}' not found".encode(), b'no devices/emulators found',
        b'transport is closing', b'connection reset by peer', b'error: closed',
    ))


def recheck_owned_device():
    try:
        owned_device()
    except subprocess.CalledProcessError as error:
        if os.environ['CI_EXPECTED_API'] != '35' or not adb_transport_interrupted(error):
            raise
        wait_for_api35_transport()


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
    return {localized_label(key, language, source) for language in ('en', 'ar')}


def localized_label(key, language, source='shared'):
    values = 'values-ar' if language == 'ar' else 'values'
    tree = ET.parse(ROOT / f'app/src/{source}/res/{values}/strings.xml')
    return next(''.join(node.itertext()) for node in tree.findall('string') if node.get('name') == key)


def contacts_crash_close(tree):
    system_nodes = [node for node in tree.iter('node') if node.get('package') == 'android']
    if any(node.get('text') == 'Contacts Storage has stopped' for node in system_nodes):
        return next((node for node in system_nodes if node.get('resource-id') == 'android:id/aerr_close'
                     and node.get('enabled') == 'true'), None)
    return None


def wait_for(package, label_values, node_class=None, *, contacts_dialog_evidence=None):
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        close = None
        try:
            raw, tree = hierarchy()
            if (contacts_dialog_evidence is not None and os.environ['CI_EXPECTED_API'] == '25'
                    and not contacts_dialog_evidence.exists() and contacts_crash_close(tree) is not None):
                owned_device()
                raw, tree = hierarchy()
                close = contacts_crash_close(tree)
        except (ET.ParseError, subprocess.CalledProcessError):
            # The accessibility hierarchy can be unavailable while an activity starts.
            time.sleep(1)
            continue
        if close is not None:
            contacts_dialog_evidence.write_bytes(raw)
            tap_node(close)
            continue
        for node in tree.iter('node'):
            text = node.get('text', '')
            if (node.get('package') == package and text in label_values
                    and (node_class is None or node.get('class') == node_class)):
                return raw, node
        time.sleep(1)
    raise TimeoutError('Expected startup/demo content not observed; no pass claimed')


def text_bounds(node):
    match = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
    if match is None:
        raise RuntimeError('Text node has no usable bounds')
    left, top, right, bottom = map(int, match.groups())
    if right <= left or bottom <= top:
        raise RuntimeError('Text node has empty bounds')
    return left, top, right, bottom


def tap_node(node, within=None):
    left, top, right, bottom = text_bounds(node)
    if within is not None:
        view_left, view_top, view_right, view_bottom = text_bounds(within)
        left, top = max(left, view_left), max(top, view_top)
        right, bottom = min(right, view_right), min(bottom, view_bottom)
        if right <= left or bottom <= top:
            raise RuntimeError('Tap target is outside the visible viewport')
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
    deadline = time.monotonic() + (30 if legacy else 15)
    observations = []
    settled = 0
    while time.monotonic() < deadline:
        try:
            provider = adb('shell', 'settings', 'get', 'system', 'font_scale', check=False, timeout=5)
            # Android 6 exposes the effective global configuration in this dump.
            config = adb('shell', 'dumpsys', 'activity', 'processes', check=False, timeout=5) if legacy else None
        except subprocess.TimeoutExpired as error:
            observations.append(dict(timedOut=error.cmd[-1]))
            settled = 0
            time.sleep(0.5)
            continue
        value = provider.stdout.decode().strip()
        number = float(value) if re.fullmatch(r'[0-9]+(?:\.[0-9]+)?', value) else None
        observation = dict(provider=number, providerDefault=value == 'null',
                           providerExitCode=provider.returncode)
        matches = provider.returncode == 0 and (number == scale or legacy and value == 'null')
        if config is not None:
            # Keep only the numeric value, never the process dump itself.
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


def wait_for_text_geometry(package, label, evidence, normal=None, *, dimensions=('width', 'height')):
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
            enlarged = normal is None or all(size[key] * 100 >= normal[key] * 115 for key in dimensions)
            bounds = left, top, right, bottom
            if enlarged and bounds == previous:
                return size
            previous = bounds if enlarged else None
        else:
            previous = None
        time.sleep(1)
    raise RuntimeError(f'Rendered text {label!r} did not settle at the expected size')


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


def disable_api35_radios(report):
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


def request_radios_off():
    adb('shell', 'svc', 'wifi', 'disable')
    adb('shell', 'svc', 'data', 'disable')


def disable_legacy_radios(report):
    # The API 25/26 AOSP Wi-Fi service rejects the shell UID. Use root only
    # for the radio requests, then restore shell before collecting evidence.
    owned_device()
    if (adb('shell', 'id', '-u').stdout.strip() != b'2000'
            or adb('shell', 'getprop', 'ro.debuggable').stdout.strip() != b'1'):
        raise RuntimeError('Legacy radio setup requires a debuggable AVD with the shell UID')
    try:
        adb('root')
        adb('wait-for-device')
        owned_device()
        if adb('shell', 'id', '-u').stdout.strip() != b'0':
            raise RuntimeError('Legacy radio setup could not obtain the root UID')
        request_radios_off()
    finally:
        adb('wait-for-device')
        owned_device()
        adb('unroot')
        adb('wait-for-device')
        owned_device()
        if adb('shell', 'id', '-u').stdout.strip() != b'2000':
            raise RuntimeError('Legacy radio setup could not restore the shell UID')
        report['radioSetupShellRestored'] = True


def disable_network_radios(report):
    if report['api'] == '35' and (report['kind'] == 'release' or 'deviceChecks' in report):
        disable_api35_radios(report)
        return
    if report['api'] in ('25', '26'):
        disable_legacy_radios(report)
    else:
        request_radios_off()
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


def require_package_absent(package):
    probe = adb('shell', 'pm', 'path', package, check=False)
    if probe.returncode not in (0, 1) or probe.stdout.strip() or probe.stderr.strip():
        raise RuntimeError(f'Package absence unconfirmed: {package}')


def install_apk(apk, api):
    if api == '25':
        # Keep the transfer separate from Package Manager on the legacy AVD.
        adb('install', '--no-streaming', '-t', str(apk), timeout=150)
    else:
        adb('install', '-t', str(apk), timeout=90)


def verify_installed_bytes(package, digest, installed):
    for attempt in range(2):
        try:
            installed_path = adb('shell', 'pm', 'path', package).stdout.decode().strip()
            if not installed_path.startswith('package:/data/app/') or '\n' in installed_path:
                raise RuntimeError('Unexpected installed APK path')
            path = installed_path.removeprefix('package:')
            if os.environ['CI_EXPECTED_API'] == '35':
                # Hash the installed bytes without transferring the full APK over a fragile ADB session.
                fields = adb('shell', f'sha256sum {shlex.quote(path)}').stdout.decode().split(maxsplit=1)
                matches = len(fields) == 2 and fields[0] == digest and fields[1].strip() == path
            else:
                with tempfile.TemporaryDirectory(dir=os.environ['RUNNER_TEMP']) as directory:
                    copy = Path(directory) / 'installed.apk'
                    adb('pull', path, str(copy))
                    matches = sha256(copy) == digest
            if not matches:
                raise RuntimeError('Installed APK differs from verified artifact')
            return
        except subprocess.CalledProcessError as error:
            if attempt or os.environ['CI_EXPECTED_API'] != '35' or not adb_transport_interrupted(error):
                raise
            print('API 35 lost ADB during installed APK readback. Waiting to verify the same installation.', flush=True)
            wait_for_api35_transport()
            if identity(package) != installed:
                raise RuntimeError('Installation identity changed after ADB reconnect') from error


def clickable_target(tree, node, package):
    parents = {child: parent for parent in tree.iter('node') for child in parent}
    while node is not None and node.get('package') == package and node.get('enabled') == 'true':
        if node.get('clickable') == 'true':
            return node
        node = parents.get(node)
    return None


def find_device_control(package, description, matches, search=None, rotation=None, *,
                        clickable=False, focused=False, failure_evidence=None, max_moves=5, timeout=30):
    deadline = time.monotonic() + timeout
    moves = 0
    last_hierarchy = None
    while time.monotonic() < deadline:
        try:
            raw, tree = hierarchy()
        except (ET.ParseError, subprocess.CalledProcessError):
            time.sleep(0.5)
            continue
        last_hierarchy = raw
        if rotation is not None and tree.get('rotation') != rotation:
            time.sleep(0.5)
            continue
        for node in tree.iter('node'):
            if node.get('package') == package and node.get('enabled') == 'true' and matches(node):
                target = clickable_target(tree, node, package) if clickable else node
                if target is not None and (not focused or target.get('focused') == 'true'):
                    return raw, target
        if search is not None and moves < max_moves:
            search(tree)
            moves += 1
        time.sleep(0.5)
    if failure_evidence is not None and last_hierarchy is not None:
        failure_evidence.write_bytes(last_hierarchy)
    raise RuntimeError(f'Expected device control: {description}')


def text_matches(label):
    return lambda node: node.get('text') == label or node.get('text', '').startswith((label + '\n', label + ', '))


def focus_with_tab(package, description, matches, **lookup):
    def tab(_tree=None):
        adb('shell', 'input', 'keyevent', 'KEYCODE_TAB')

    tab()
    return find_device_control(package, description, matches, tab, focused=True, **lookup)


def display_size():
    png = adb('exec-out', 'screencap', '-p').stdout
    if len(png) < 24 or png[:8] != b'\x89PNG\r\n\x1a\n' or png[12:16] != b'IHDR':
        raise RuntimeError('Unable to determine the device display size')
    return int.from_bytes(png[16:20], 'big'), int.from_bytes(png[20:24], 'big')


def scroll_down(_tree, x_ratio=0.5, *, bounds=None):
    left, top, right, bottom = bounds or (0, 0, *display_size())
    height = bottom - top
    x = str(left + round((right - left) * x_ratio))
    adb('shell', 'input', 'swipe', x, str(top + height * 3 // 4), x, str(top + height // 3), '350')


def restore_rotation_settings(original, evidence):
    observed = {}
    observations = []
    # Window Manager applies settings changes through observers. Confirm the
    # original values across two reads and reissue only values that disagree.
    try:
        for attempt in range(2):
            for name in reversed(original):
                if observed.get(name) != original[name]:
                    value = original[name]
                    arguments = ('delete', 'system', name) if value == 'null' else ('put', 'system', name, value)
                    adb('shell', 'settings', *arguments, timeout=5)
            deadline = time.monotonic() + 5
            matches = 0
            while time.monotonic() < deadline:
                observed = {name: adb('shell', 'settings', 'get', 'system', name, timeout=5)
                            .stdout.decode().strip() for name in original}
                observations.append(dict(observed, attempt=attempt + 1))
                matches = matches + 1 if observed == original else 0
                if matches == 2:
                    return
                time.sleep(0.5)
        raise RuntimeError(f'Rotation configuration restore unconfirmed: expected {original}, last read {observed}')
    finally:
        evidence.write_text(json.dumps(dict(original=original, observations=observations), indent=2) + '\n')


def verify_rotation(package, label, output):
    raw, _ = find_device_control(package, label, text_matches(label), rotation='0')
    output.with_name(output.stem + '-portrait.xml').write_bytes(raw)
    settings = ('accelerometer_rotation', 'user_rotation')
    original = {name: adb('shell', 'settings', 'get', 'system', name).stdout.decode().strip() for name in settings}
    if (original['accelerometer_rotation'] not in ('null', '0', '1')
            or original['user_rotation'] not in ('null', '0', '1', '2', '3')):
        raise RuntimeError('Unexpected initial rotation configuration')
    try:
        adb('shell', 'settings', 'put', 'system', 'accelerometer_rotation', '0')
        adb('shell', 'settings', 'put', 'system', 'user_rotation', '1')
        raw, _ = find_device_control(package, label, text_matches(label), rotation='1')
        output.with_name(output.stem + '-landscape.xml').write_bytes(raw)
    finally:
        owned_device()
        restore_rotation_settings(original, output.with_name(output.stem + '-rotation-settings.json'))
    find_device_control(package, label, text_matches(label), rotation='0')


def verify_main_controls(package, output, report):
    def setup_viewport(tree):
        return next((node for node in tree.iter('node')
                     if node.get('package') == package and node.get('scrollable') == 'true'), None)

    def scroll_setup(tree):
        # The keyboard can cover the lower half of the physical display.
        viewport = setup_viewport(tree)
        if viewport is not None:
            scroll_down(tree, bounds=text_bounds(viewport))

    def select_language(current_language, choice):
        prefix = localized_label('language_picker_selection', current_language).split('%1$s')[0]
        _, picker = find_device_control(package, 'language picker',
                                        lambda node: node.get('text', '').startswith(prefix), scroll_down)
        tap_node(picker)
        _, option = find_device_control(package, choice, text_matches(choice))
        tap_node(option)

    checks = report['deviceChecks']
    arabic_start = localized_label('launch_connect_server', 'ar')
    start = localized_label('launch_connect_server', 'en')
    _, initial = wait_for(package, {arabic_start, start})
    if initial.get('text') == start:
        select_language('en', 'العربية')
    raw, _ = find_device_control(package, arabic_start, text_matches(arabic_start),
                                 failure_evidence=output / 'startup-ar-search.xml')
    (output / 'startup-ar.xml').write_bytes(raw)
    checks.append('arabic-startup')
    select_language('ar', 'English')
    raw, connect = find_device_control(package, start, text_matches(start),
                                       failure_evidence=output / 'startup-en-search.xml')
    (output / 'startup-en.xml').write_bytes(raw)
    checks.append('english-startup')
    tap_node(connect)
    title = localized_label('server_setup_title', 'en')
    verify_rotation(package, title, output / 'setup.xml')
    checks.append('setup-rotation')

    raw, _ = focus_with_tab(package, 'keyboard focus in server address',
                            lambda node: node.get('class') == 'android.widget.EditText')
    (output / 'keyboard-focus.xml').write_bytes(raw)
    adb('shell', 'input', 'text', 'invalid-address')
    submit = localized_label('server_continue', 'en')
    raw, button = find_device_control(package, submit, text_matches(submit), scroll_setup, clickable=True)
    (output / 'setup-submit.xml').write_bytes(raw)
    viewport = setup_viewport(ET.fromstring(raw))
    if viewport is None:
        raise RuntimeError('Server setup viewport missing before submission')
    tap_node(button, within=viewport)
    error = localized_label('server_invalid_address', 'en')
    raw, _ = find_device_control(package, error, text_matches(error), scroll_setup)
    (output / 'validation.xml').write_bytes(raw)
    checks.append('keyboard-validation')

    # Relaunch verifies the language preference and clears the unsaved address.
    adb('shell', 'am', 'force-stop', package)
    adb('shell', 'am', 'start', '-W', '-n', package + '/.MainActivity')
    _, connect = find_device_control(package, start, text_matches(start))
    tap_node(connect)
    # The back bar fixes the heading width to the available space.
    normal = wait_for_text_geometry(package, title, output / 'setup-normal-text.xml')
    set_font_scale(1.3, report)
    large = wait_for_text_geometry(package, title, output / 'setup-large-text.xml', normal, dimensions=('height',))
    report['mainFontBounds'] = dict(normal=normal, large=large)
    screenshot(output, 'setup-large-text')
    checks.append('large-text')


def demo_menu(package, language, evidence):
    label = localized_label('demo_navigation', language, 'demo')
    raw, menu = find_device_control(package, label, lambda node: node.get('content-desc') == label, clickable=True)
    left, top, right, bottom = text_bounds(menu)
    width, _ = display_size()
    if (left + right > width) != (language == 'ar'):
        raise RuntimeError(f'Demo navigation control did not mirror for {language}')
    density = adb('shell', 'wm', 'density').stdout.decode()
    dpis = re.findall(r'^(?:Physical|Override) density: (\d+)\s*$', density, re.M)
    if not dpis or min(right - left, bottom - top) < round(48 * int(dpis[-1]) / 160):
        raise RuntimeError('Demo navigation control does not expose a 48 dp touch target')
    evidence.write_bytes(raw)
    return menu


def verify_demo_library(package, language, output):
    menu = demo_menu(package, language, output / f'navigation-{language}.xml')
    if language == 'en':
        label = localized_label('demo_navigation', language, 'demo')
        # Home actions can precede the shell controls in keyboard traversal.
        raw, _ = focus_with_tab(package, 'keyboard focus in demo navigation',
                                lambda node: node.get('content-desc') == label, clickable=True,
                                max_moves=24, timeout=90,
                                failure_evidence=output / 'navigation-keyboard-focus-search.xml')
        (output / 'navigation-keyboard-focus.xml').write_bytes(raw)
        result = adb('shell', 'input', 'keyevent', 'KEYCODE_ENTER')
        diagnostic = (result.stdout + result.stderr).decode(errors='replace').strip()
        if diagnostic:
            raise RuntimeError(f'Demo menu key injection reported an error: {diagnostic.splitlines()[0]}')
    else:
        tap_node(menu)
    settings = localized_label('nav_settings', language)
    raw, _ = find_device_control(package, 'Settings in the secondary drawer', text_matches(settings), clickable=True,
                                 failure_evidence=output / f'navigation-{language}-drawer-search.xml')
    (output / f'navigation-{language}-drawer.xml').write_bytes(raw)
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK')
    # Wait for the shell to become accessible again before tapping through it.
    demo_menu(package, language, output / f'navigation-{language}-drawer-closed.xml')
    tab = localized_label('nav_library_short', language)
    _, library = find_device_control(package, 'Library primary tab', text_matches(tab), clickable=True)
    tap_node(library)
    title = localized_label('question_library', language)
    find_device_control(package, 'Library top-bar title', text_matches(title),
                        failure_evidence=output / f'library-{language}-title-search.xml')
    practice_prefix = localized_label('library_practice', language).split('%1$s')[0]
    raw, _ = find_device_control(package, 'practice available in the populated Library',
                                lambda node: node.get('text', '').startswith(practice_prefix), scroll_down, clickable=True)
    (output / f'library-{language}.xml').write_bytes(raw)


def verify_demo_controls(package, output, report):
    def select_language(current_language, target_language, choice):
        tap_node(demo_menu(package, current_language,
                           output / f'navigation-{current_language}-language-picker.xml'))
        settings_label = localized_label('nav_settings', current_language)
        _, settings = find_device_control(package, settings_label, text_matches(settings_label),
                                          lambda tree: scroll_down(tree, 0.75), clickable=True)
        tap_node(settings)
        language = localized_label('language', current_language)
        _, section = find_device_control(package, language, text_matches(language), scroll_down, clickable=True)
        tap_node(section)
        _, option = find_device_control(package, choice, text_matches(choice), scroll_down, clickable=True)
        tap_node(option)
        intro = localized_label('home_intro', target_language)
        find_device_control(package, intro, text_matches(intro),
                            failure_evidence=output / f'home-{target_language}-language-search.xml')

    checks = report['deviceChecks']
    set_font_scale(1.0, report)
    arabic_intro = localized_label('home_intro', 'ar')
    english_intro = localized_label('home_intro', 'en')
    _, initial = wait_for(package, {arabic_intro, english_intro})
    if initial.get('text') == english_intro:
        select_language('en', 'ar', 'العربية')
    verify_demo_library(package, 'ar', output)
    checks.append('arabic-rtl-navigation')
    select_language('ar', 'en', 'English')
    verify_demo_library(package, 'en', output)
    checks.append('english-ltr-navigation')
    settings_en = localized_label('nav_settings', 'en')
    _, settings = find_device_control(package, 'Settings shortcut',
                                      lambda node: node.get('content-desc') == settings_en, clickable=True)
    tap_node(settings)
    settings_content = localized_label('preferences_local', 'en')
    verify_rotation(package, settings_content, output / 'settings.xml')
    checks.append('settings-rotation')


def api25_demo_zygote_crash(log, package):
    activity = re.escape(package + '/.DemoActivity')
    starts = list(re.finditer(rf'ActivityManager: START u0 .*cmp={activity}(?:[ }}])', log))
    if not starts:
        return False
    since_start = log[starts[-1].end():]
    process = re.search(rf'ActivityManager: Start proc (\d+):{re.escape(package)}/', since_start)
    if process is None:
        return False
    crash = re.search(rf'pid: {process[1]}, tid: {process[1]}, name: main  >>> zygote64 <<<', since_start)
    return crash is not None and 'Zygote.nativeForkAndSpecialize' in since_start[crash.end():]


def relaunch_demo_home(package, api, home_labels, evidence):
    for attempt in range(2 if api == '25' else 1):
        owned_device()
        # A regular start can just foreground a task still showing Settings.
        launch = adb('shell', 'am', 'start', '-S', '-n', package + '/.DemoActivity')
        with evidence.open('ab') as stream:
            stream.write(launch.stdout + launch.stderr)
        try:
            wait_for(package, home_labels,
                     contacts_dialog_evidence=evidence.with_name(evidence.stem + '-contacts-dialog.xml'))
            return
        except TimeoutError:
            if api != '25' or attempt:
                raise
            log = adb('logcat', '-d', '-t', '1500').stdout
            if not api25_demo_zygote_crash(log.decode(errors='replace'), package):
                raise
            evidence.with_name(evidence.stem + '-zygote-crash.txt').write_bytes(log)


def verify_coinstallation(demo, demo_identity, output, report):
    recheck_owned_device()
    main = PACKAGES['main']
    require_package_absent(main)
    apk = BUNDLE / 'main.apk'
    digest = read_receipt(BUNDLE / RECEIPT)['main']
    if apk.is_symlink() or sha256(apk) != digest:
        raise RuntimeError('Main APK does not match the current receipt')
    install_apk(apk, report['api'])
    main_identity = identity(main)
    completed = False
    try:
        verify_installed_bytes(main, digest, main_identity)
        if identity(demo) != demo_identity or main_identity['userId'] == demo_identity['userId']:
            raise RuntimeError('Co-installed packages lack independent identities')
        adb('shell', 'am', 'start', '-W', '-n', main + '/.MainActivity')
        raw, _ = wait_for(main, labels('launch_connect_server'),
                          contacts_dialog_evidence=output / 'coinstalled-contacts-dialog.xml')
        (output / 'coinstalled-main.xml').write_bytes(raw)
        relaunch_demo_home(demo, report['api'], {localized_label('home_intro', 'en')},
                           output / 'coinstalled-demo-launch.txt')
        demo_menu(demo, 'en', output / 'coinstalled-demo.xml')
        completed = True
    finally:
        try:
            recheck_owned_device()
            if identity(main) != main_identity:
                raise RuntimeError('Co-installed package identity changed; refusing cleanup')
            adb('uninstall', main)
            require_package_absent(main)
        except Exception as cleanup_error:
            report['cleanupErrors'].append(f'Co-installed Main cleanup unconfirmed: {cleanup_error}')
            if completed:
                raise
    report['deviceChecks'].append('co-installation')


def start_console_recording(path, log):
    # API 25's AOSP image has no guest screenrecord. The emulator writes
    # this WebM directly to the runner using its bounded console recorder.
    if path.exists() or any(character.isspace() for character in str(path)):
        raise RuntimeError('Console recording requires a fresh path without whitespace')
    result = adb('emu', 'screenrecord', 'start', '--time-limit', str(CONSOLE_RECORDING_SECONDS),
                 str(path), check=False)
    response = result.stdout + result.stderr
    log.write(response)
    if result.returncode or b'KO:' in response:
        raise RuntimeError('Emulator console could not start the launch recording')
    return time.monotonic() + CONSOLE_RECORDING_SECONDS


def finish_console_recording(path, recording_end):
    # Let the emulator close the container on its own after the time limit.
    time.sleep(max(0, recording_end + 2 - time.monotonic()))
    if not path.is_file():
        raise RuntimeError('Emulator console recording was not created')
    data = path.read_bytes()
    if not data.startswith(b'\x1a\x45\xdf\xa3') or b'\x1f\x43\xb6\x75' not in data:
        raise RuntimeError('Emulator console recording has no WebM media cluster')


def capture(kind, demo=False, device_checks=False):
    app = 'demo' if demo else 'main'
    package = PACKAGES[app]
    activity = '.DemoActivity' if demo else '.MainActivity'
    output = OUTPUT / app
    output.mkdir(parents=True, exist_ok=True)
    report = dict(origin(), api=os.environ['CI_EXPECTED_API'], avd=os.environ['CI_AVD_NAME'], serial=SERIAL,
                  package=package, kind=kind, phase='prepare', captures=[], cleanupErrors=[], inProgress=True)
    if device_checks:
        report['deviceChecks'] = []
    record_report(output, report)
    ownership_verified = False
    font_changed = False
    installed = None
    installation_started = False
    recorder = None
    recorder_log = None
    console_recording_end = None
    signing_workspace = None
    remote = f'/sdcard/mukhtabir-ci-{report["run"]}-{report["attempt"]}-{app}.mp4'
    try:
        if report['api'] == '35':
            wait_for_api35_transport()
        else:
            owned_device()
        ownership_verified = True
        require_package_absent(package)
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
        report['phase'] = 'install and verify APK'
        install_apk(apk, report['api'])
        installed = identity(package)
        report['installation'] = installed
        verify_installed_bytes(package, report['apkSha256'], installed)
        report['installedBytesMatch'] = True
        report['phase'] = 'disable network radios'
        disable_network_radios(report)
        if demo or device_checks:
            report['phase'] = 'normal font configuration'
            font_changed = True
            font = report['fontScaleEvidence'] = dict(normalScale=set_font_scale(1.0, report))
        recorder_log = (output / 'recorder.log').open('wb')
        report['phase'] = 'start launch recording'
        if report['api'] == '25':
            console_recording_end = start_console_recording(output / 'launch.webm', recorder_log)
        else:
            recorder = subprocess.Popen(['adb', '-s', SERIAL, 'shell', 'screenrecord', '--size', '360x640',
                                         '--bit-rate', '1000000', '--time-limit', '45', remote],
                                        stdout=recorder_log, stderr=subprocess.STDOUT)
        report['phase'] = 'startup'
        launch = adb('shell', 'am', 'start', '-W', '-n', package + '/' + activity)
        (output / 'launch.txt').write_bytes(launch.stdout + launch.stderr)
        contacts_dialog = output / 'startup-contacts-dialog.xml'
        if demo:
            wait_for(package, labels('home_intro'), contacts_dialog_evidence=contacts_dialog)
            wait_for(package, labels('demo_app_title', 'demo'))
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
            relaunch_demo_home(package, report['api'], labels('home_intro'), output / 'launch-large-text.txt')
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
            raw, _ = wait_for(package, labels('launch_connect_server') | labels('server_setup_title'),
                              contacts_dialog_evidence=contacts_dialog)
            (output / 'startup.xml').write_bytes(raw)
            screenshot(output, 'startup')
            report['captures'].append('startup')
        if device_checks:
            report['phase'] = 'device UI checks'
            record_report(output, report)
            if demo:
                verify_demo_controls(package, output, report)
                verify_coinstallation(package, installed, output, report)
            else:
                verify_main_controls(package, output, report)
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
        if isinstance(error, subprocess.CalledProcessError) and error.stderr:
            report['failureStderr'] = error.stderr.decode(errors='replace').strip()[:1000]
        if ownership_verified:
            try:
                recheck_owned_device()
                screenshot(output, 'failure')
                log = adb('logcat', '-d', '-t', '1500', check=False)
                (output / 'failure-logcat.txt').write_bytes(log.stdout + log.stderr)
            except Exception:
                report['cleanupErrors'].append('Failure capture unavailable')
        raise
    finally:
        if console_recording_end is not None:
            try:
                owned_device()
                finish_console_recording(output / 'launch.webm', console_recording_end)
                report['recordingRetained'] = True
                report['recordingFormat'] = 'webm'
            except Exception as error:
                report['cleanupErrors'].append(f'Console recording incomplete: {error}')
        if recorder is not None:
            try:
                recheck_owned_device()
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
                recheck_owned_device()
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
                require_package_absent(package)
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
        scope = ('Device checks: ' + ', '.join(report['deviceChecks']) + '.\n'
                 if device_checks else 'Startup and demo capture.\n')
        text = ('## Emulator visual capture\n\n' + f'{kind} build; API {report["api"]}; last phase: {report["phase"]}.\n'
                + f'Captured: {", ".join(report["captures"]) or "none"}. Cleanup/capture limitations: {len(report["cleanupErrors"])}.\n\n'
                + scope + 'Live server behavior, TalkBack traversal and human visual acceptance require separate evidence.\n'
                'Network radios were requested off; this is not packet-level network isolation proof.\n')
        (output / 'results.md').write_text(text)
        with Path(os.environ['GITHUB_STEP_SUMMARY']).open('a') as summary:
            summary.write(text)
    if report['cleanupErrors']:
        raise RuntimeError('Evidence/cleanup incomplete; inspect the retained report')


if __name__ == '__main__':
    kind = os.environ.get('CI_CAPTURE_KIND', 'debug')
    checks = os.environ.get('CI_EMULATOR_CHECKS', 'capture')
    if (kind not in ('debug', 'release') or checks not in ('capture', 'device')
            or (kind == 'release' and checks != 'capture')):
        raise RuntimeError('Unexpected emulator build type or check selection')
    capture(kind, device_checks=checks == 'device')
    if kind == 'debug':
        capture(kind, demo=True, device_checks=checks == 'device')
