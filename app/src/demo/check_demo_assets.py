"""Verify the bundled demo assets against their local reviewed exports."""

import json
import re
from uuid import UUID

from export_medyear5 import ANDROID, ASSETS, demo_id, load_json, load_reviewed_json, make_snapshot


IMPORT_DATA = ANDROID.with_name('backend') / 'import_data'
REVIEWED = IMPORT_DATA / 'extracted_and_reviewed'
FIXTURES = ASSETS.parent / 'java/com/mukhtabir/android/demo/DemoFixtures.kt'


def read_export(path, count, expected_hash=None):
    rows = load_reviewed_json(path, expected_hash) if expected_hash is not None else load_json(path)
    if not isinstance(rows, list) or len(rows) != count:
        raise ValueError(f'Export question count differs from its manifest: {path}')
    return rows


def with_demo_id(row):
    return {**row, 'id': demo_id(UUID(row['uuid']))}


def exam_rows():
    manifest = load_json(IMPORT_DATA / 'import_manifest.json')
    rows = []
    for entry in manifest['imports']:
        rows.extend(read_export(IMPORT_DATA / entry['json'], entry['rows'], entry['sha256']['json']))
    if len(rows) != manifest['canonical_exam_rows']:
        raise ValueError('Canonical exam manifest total differs from its selected exports')
    return [with_demo_id(row) for row in rows]


def pretest_rows():
    folder = REVIEWED / 'pretest_psychiatry14_ar'
    manifest = load_json(folder / 'manifest.json')
    rows = []
    for entry in manifest['files']:
        for row in read_export(folder / entry['json'], entry['questions']):
            question = with_demo_id(row)
            question['category'] = demo_id(UUID(question.pop('category_uuid')))
            if 'case_uuid' in question:
                # The demo uses a nested case with a numeric ID. Its export key stays in the source.
                question.pop('case_key')
                question['case'] = {
                    'id': demo_id(UUID(question.pop('case_uuid'))),
                    'title': question.pop('case_title'),
                    'stem': question.pop('case_stem'),
                    'translations': question.pop('case_translations'),
                }
            rows.append(question)
    if len(rows) != manifest['import_questions']:
        raise ValueError('PreTest manifest total differs from its chapter exports')
    return rows


def behavioral_and_board_rows():
    rows = []
    for name in ('behavioral_psychology', 'syrian_board_april_2026', 'syrian_board_january_2026'):
        folder = REVIEWED / name
        validation = load_json(folder / 'review/validation.json')
        rows.extend(read_export(
            folder / 'import/questions.json', validation['import_rows'], validation['import_sha256']['questions.json'],
        ))
    return [with_demo_id(row) for row in rows]


def check_assets():
    expected_by_asset = {
        'reviewed_questions.json': exam_rows,
        'pretest_psychiatry14.json': pretest_rows,
        'medicine_year_5.json': lambda: json.loads(make_snapshot()),
        'behavioral_and_syrian_board_2026.json': behavioral_and_board_rows,
    }
    loaded_names = re.findall(r'\bloadQuestions\(\s*"([^"]+)"\s*\)', FIXTURES.read_text(encoding='utf-8'))
    if sorted(loaded_names) != sorted(expected_by_asset):
        raise ValueError(f'DemoFixtures loads {loaded_names}; expected each of {list(expected_by_asset)} once')

    question_ids = set()
    question_uuids = set()
    counts = {}
    for name, load_expected in expected_by_asset.items():
        expected = load_expected()
        actual = load_json(ASSETS / name)
        if not isinstance(actual, list) or len(actual) != len(expected):
            raise ValueError(f'{name}: expected {len(expected)} questions from the reviewed exports')
        for index, (row, source) in enumerate(zip(actual, expected), start=1):
            # Compare JSON types as well as values. Python treats 1, 1.0 and True as equal.
            if json.dumps(row, sort_keys=True) != json.dumps(source, sort_keys=True):
                raise ValueError(f'{name}: row {index} differs from reviewed question {source["uuid"]}')
            uid, question_id = row['uuid'], row['id']
            if uid in question_uuids or question_id in question_ids:
                raise ValueError(f'{name}: duplicate demo question identity {uid} ({question_id})')
            question_uuids.add(uid)
            question_ids.add(question_id)
        counts[name] = len(actual)
    return counts


if __name__ == '__main__':
    try:
        verified = check_assets()
    except (OSError, KeyError, TypeError, ValueError) as error:
        raise SystemExit(f'Demo asset check failed: {error}') from None
    for asset, count in verified.items():
        print(f'{asset}: {count} questions match the reviewed exports.')
    print(f'{sum(verified.values())} unique demo questions verified.')
