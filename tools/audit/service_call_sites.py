#!/usr/bin/env python3
"""Check that a screen widened to a learner interface only calls members that interface has.

    python3 tools/audit/service_call_sites.py

This is the check that caught a real compile break during C11 step 1b: `MasterExamsViewModel`
called `service.notices()` while its parameter had been widened to `LearnerMasterExams`, and
`notices()` lived on `LearnerNotices`. No compiler was available, so the break was found by
reading call sites against interface members — which is the whole reason this exists.

It is also the reason `LearnerMasterExams` declares `notices()` today.

The same logic runs in `symbol-check.py` (`screen.*` checks). This standalone version is for
working on a *new* widening without running the whole gate, and for answering "what does this
screen actually need?" while choosing an interface.

Keep WIDENED in step with reality: a file missing here is a file nobody is checking.
"""

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
INTERFACES = ROOT / "app/src/shared/java/com/mukhtabir/android/data/remote/LearnerServices.kt"

# file -> (receiver name used in that file, interface it is typed as)
WIDENED = {
    "app/src/main/java/com/mukhtabir/android/ui/knowledge/KnowledgeMapScreen.kt": ("service", "LearnerKnowledge"),
    "app/src/main/java/com/mukhtabir/android/ui/knowledge/KnowledgeDetailScreen.kt": ("service", "LearnerKnowledge"),
    "app/src/main/java/com/mukhtabir/android/ui/knowledge/ClinicalCasesScreen.kt": ("service", "LearnerCases"),
    "app/src/main/java/com/mukhtabir/android/ui/masterexams/MasterExamsScreen.kt": ("service", "LearnerMasterExams"),
    "app/src/main/java/com/mukhtabir/android/ui/masterexams/MasterExamsViewModel.kt": ("service", "LearnerMasterExams"),
    "app/src/main/java/com/mukhtabir/android/ui/notices/NoticesScreen.kt": ("service", "LearnerNotices"),
    "app/src/main/java/com/mukhtabir/android/ui/notices/NoticesViewModel.kt": ("service", "LearnerNotices"),
}


def interface_members(text, name):
    body = re.search(r"interface " + name + r"\s*\{(.*?)\n\}", text, re.S)
    if not body:
        return None
    return set(re.findall(r"suspend fun (\w+)\s*\(", body.group(1)))


def main():
    interfaces_text = INTERFACES.read_text(encoding="utf-8")
    problems = 0

    for rel, (receiver, iface) in WIDENED.items():
        path = ROOT / rel
        if not path.exists():
            print(f"MISSING  {rel}")
            problems += 1
            continue
        members = interface_members(interfaces_text, iface)
        if members is None:
            print(f"MISSING  interface {iface} (declared in LearnerServices.kt?)")
            problems += 1
            continue
        text = path.read_text(encoding="utf-8")
        called = set(re.findall(r"\b" + receiver + r"\.(\w+)\s*[(<]", text))
        extra = sorted(called - members)
        status = "OK  " if not extra else "FAIL"
        print(f"{status} {path.name:28} as {iface:20} calls {sorted(called)}")
        for name in extra:
            print(f"       -> {name}() is not on {iface}. Either add it to the interface or")
            print(f"          keep this parameter typed as the concrete class.")
            problems += 1

    print()
    if problems:
        print(f"{problems} problem(s): a widened screen calls a member its interface lacks.")
        return 1
    print("All widened screens only call members their interface declares.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
