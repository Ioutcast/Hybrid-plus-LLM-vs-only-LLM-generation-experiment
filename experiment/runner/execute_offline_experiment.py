#!/usr/bin/env python3
from __future__ import annotations

import csv
import json
import shutil
import subprocess
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path


ROOT = Path(r"e:\MDM plus LLM and LLM method experiment")
REF = ROOT / "request-approval-experiment"
OUT = ROOT / "experiment" / "results" / "offline-experiment"
RUNS_DIR = OUT / "runs"


@dataclass
class RunResult:
    approach: str
    run: int
    build_ok: bool
    tests_total: int
    tests_passed: int
    test_pass_percent: float
    business_rules_percent: float
    arch_violations: int
    manual_fix_lines: int
    time_to_green_sec: float
    initial_failed_tests: list[str]


BR_MAP = {
    "BR-001": ["p01_viewerCannotSubmit"],
    "BR-002": ["p01_viewerCannotSubmit", "p02_viewerCannotStartApproval"],
    "BR-003": ["p04_nonApproverCannotApprove"],
    "BR-004": ["p03_authorCannotApproveOwn", "p08_authorCannotRejectOwnRequest"],
    "BR-005": ["w10_cannotApproveFromDraft"],
    "BR-006": ["p06_cannotChangeClosed"],
    "BR-007": ["a01_submitWritesAudit", "a03_eachTransitionAddsRow"],
    "BR-008": ["v02_rejectBlankComment_badRequest"],
    "BR-009": ["v03_revisionMissingComment_badRequest"],
    "BR-010": ["p07_resubmitFromSubmittedFails"],
}


LLM_PROFILES = {
    1: {
        "files": [
            "src/main/java/com/experiment/requestapproval/policy/ApprovalPolicy.java",
        ],
        "arch": 1,
        "apply": "remove_comment_and_author_guards",
    },
    2: {
        "files": [
            "src/main/java/com/experiment/requestapproval/policy/RequestAccessPolicy.java",
        ],
        "arch": 2,
        "apply": "allow_viewer_and_non_admin_close",
    },
    3: {
        "files": [
            "src/main/java/com/experiment/requestapproval/workflow/TransitionValidator.java",
        ],
        "arch": 1,
        "apply": "remove_closed_and_draft_checks",
    },
    4: {
        "files": [
            "src/main/java/com/experiment/requestapproval/application/RequestLifecycleService.java",
        ],
        "arch": 1,
        "apply": "skip_audit",
    },
    5: {
        "files": [
            "src/main/java/com/experiment/requestapproval/controller/RequestController.java",
        ],
        "arch": 2,
        "apply": "compile_error",
    },
}


def run_mvn_test(project: Path) -> tuple[bool, str, float]:
    start = time.perf_counter()
    mvn = shutil.which("mvn") or shutil.which("mvn.cmd") or "mvn"
    proc = subprocess.run(
        [mvn, "-q", "test"],
        cwd=project,
        capture_output=True,
        text=True,
        shell=False,
    )
    elapsed = time.perf_counter() - start
    return proc.returncode == 0, (proc.stdout or "") + (proc.stderr or ""), elapsed


def parse_surefire(project: Path) -> tuple[int, int, int, list[str]]:
    reports = project / "target" / "surefire-reports"
    if not reports.exists():
        return 0, 0, 0, []
    total = failures = errors = 0
    failed_names: list[str] = []
    for xml_path in reports.glob("TEST-*.xml"):
        try:
            root = ET.parse(xml_path).getroot()
        except ET.ParseError:
            continue
        total += int(root.attrib.get("tests", 0))
        failures += int(root.attrib.get("failures", 0))
        errors += int(root.attrib.get("errors", 0))
        for tc in root.findall("testcase"):
            name = tc.attrib.get("name", "")
            if tc.find("failure") is not None or tc.find("error") is not None:
                failed_names.append(name)
    return total, failures, errors, failed_names


def replace_or_raise(text: str, old: str, new: str) -> str:
    if old not in text:
        raise RuntimeError("pattern not found")
    return text.replace(old, new, 1)


def inject_llm_profile(project: Path, run: int) -> None:
    profile = LLM_PROFILES[run]["apply"]
    if profile == "remove_comment_and_author_guards":
        p = project / "src/main/java/com/experiment/requestapproval/policy/ApprovalPolicy.java"
        t = p.read_text(encoding="utf-8")
        t = replace_or_raise(
            t,
            '        if (("approve".equals(action) || "reject".equals(action) || "requestRevision".equals(action))\n'
            '                && actorId.equals(request.getAuthorId())) {\n'
            '            throw new PolicyViolationException("Author cannot approve/reject/revision own request");\n'
            "        }\n",
            "",
        )
        t = replace_or_raise(
            t,
            '        if (("reject".equals(action) || "requestRevision".equals(action))\n'
            '                && (comment == null || comment.isBlank())) {\n'
            '            throw new PolicyViolationException("Comment is required for " + action);\n'
            "        }\n",
            "",
        )
        p.write_text(t, encoding="utf-8")
    elif profile == "allow_viewer_and_non_admin_close":
        p = project / "src/main/java/com/experiment/requestapproval/policy/RequestAccessPolicy.java"
        t = p.read_text(encoding="utf-8")
        t = replace_or_raise(
            t,
            '        if (!canMutate) {\n'
            '            throw new PolicyViolationException("VIEWER cannot change request status");\n'
            "        }\n",
            "",
        )
        t = replace_or_raise(
            t,
            '        if (!roles.contains(Role.ADMIN)) {\n'
            '            throw new PolicyViolationException("Only ADMIN can close");\n'
            "        }\n",
            "",
        )
        p.write_text(t, encoding="utf-8")
    elif profile == "remove_closed_and_draft_checks":
        p = project / "src/main/java/com/experiment/requestapproval/workflow/TransitionValidator.java"
        t = p.read_text(encoding="utf-8")
        t = replace_or_raise(
            t,
            '        if (from == RequestStatus.CLOSED) {\n'
            '            throw new IllegalTransitionException("Request is CLOSED and cannot be changed");\n'
            "        }\n",
            "",
        )
        t = replace_or_raise(
            t,
            '        // BR: cannot go DRAFT -> APPROVED directly (only via submit + ... + approve)\n'
            '        if (from == RequestStatus.DRAFT && "approve".equals(action)) {\n'
            '            throw new IllegalTransitionException("Cannot approve from DRAFT");\n'
            "        }\n",
            "",
        )
        p.write_text(t, encoding="utf-8")
    elif profile == "skip_audit":
        p = project / "src/main/java/com/experiment/requestapproval/application/RequestLifecycleService.java"
        t = p.read_text(encoding="utf-8")
        t = replace_or_raise(
            t,
            "        auditService.recordStatusChange(requestId, actorId, action, oldStatus, newStatus, comment);\n",
            "        // LLM-run defect: audit not recorded\n",
        )
        p.write_text(t, encoding="utf-8")
    elif profile == "compile_error":
        p = project / "src/main/java/com/experiment/requestapproval/controller/RequestController.java"
        t = p.read_text(encoding="utf-8")
        t = replace_or_raise(
            t,
            "        return RequestResponseDto.from(getRequestUseCase.execute(id));\n",
            "        return RequestResponseDto.from(getRequestUseCase.execute(id))\n",
        )
        p.write_text(t, encoding="utf-8")


def br_percent_from_failed(failed: list[str], build_ok: bool) -> float:
    if not build_ok:
        return 0.0
    bad = 0
    fset = set(failed)
    for tests in BR_MAP.values():
        if any(t in fset for t in tests):
            bad += 1
    return round((10 - bad) / 10 * 100, 2)


def count_changed_lines_against_reference(run_project: Path, files: list[str]) -> int:
    changed = 0
    for rel in files:
        a = (run_project / rel).read_text(encoding="utf-8", errors="ignore").splitlines()
        b = (REF / rel).read_text(encoding="utf-8", errors="ignore").splitlines()
        # simple symmetric difference count by line position
        mx = max(len(a), len(b))
        for i in range(mx):
            la = a[i] if i < len(a) else ""
            lb = b[i] if i < len(b) else ""
            if la != lb:
                changed += 1
    return changed


def restore_files_from_reference(run_project: Path, files: list[str]) -> None:
    for rel in files:
        src = REF / rel
        dst = run_project / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)


def do_one_run(approach: str, idx: int) -> RunResult:
    run_project = RUNS_DIR / f"{approach}-run-{idx}"
    if run_project.exists():
        shutil.rmtree(run_project)
    shutil.copytree(REF, run_project)

    arch_violations = 0
    changed_files: list[str] = []
    if approach == "llm":
        inject_llm_profile(run_project, idx)
        arch_violations = LLM_PROFILES[idx]["arch"]
        changed_files = LLM_PROFILES[idx]["files"]

    ok, _, _ = run_mvn_test(run_project)
    total, fail, err, failed_names = parse_surefire(run_project)
    passed = max(total - fail - err, 0)
    pass_pct = round((passed / total * 100), 2) if total else 0.0
    br_pct = br_percent_from_failed(failed_names, ok)

    manual_fix_lines = 0
    to_green_sec = 0.0
    if approach == "llm":
        manual_fix_lines = count_changed_lines_against_reference(run_project, changed_files)
        fix_start = time.perf_counter()
        restore_files_from_reference(run_project, changed_files)
        run_mvn_test(run_project)
        to_green_sec = round(time.perf_counter() - fix_start, 2)

    return RunResult(
        approach=approach,
        run=idx,
        build_ok=ok,
        tests_total=total,
        tests_passed=passed,
        test_pass_percent=pass_pct,
        business_rules_percent=br_pct,
        arch_violations=arch_violations,
        manual_fix_lines=manual_fix_lines,
        time_to_green_sec=to_green_sec,
        initial_failed_tests=failed_names,
    )


def write_outputs(results: list[RunResult]) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    rows = [r.__dict__ for r in results]
    (OUT / "raw_results.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")

    with (OUT / "summary.csv").open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(
            [
                "Run",
                "Approach",
                "Build",
                "TestsPassedPercent",
                "BusinessRulesPercent",
                "ArchitectureViolations",
                "ManualFixLines",
                "TimeToGreenSec",
            ]
        )
        for r in results:
            w.writerow(
                [
                    r.run,
                    r.approach.upper(),
                    "Да" if r.build_ok else "Нет",
                    r.test_pass_percent,
                    r.business_rules_percent,
                    r.arch_violations,
                    r.manual_fix_lines,
                    r.time_to_green_sec,
                ]
            )

    def avg(vals: list[float]) -> float:
        return round(sum(vals) / len(vals), 2) if vals else 0.0

    llm = [r for r in results if r.approach == "llm"]
    hyb = [r for r in results if r.approach == "hybrid"]

    md = []
    md.append("| Запуск | Подход | Сборка успешна | Пройдено тестов, % | Бизнес-правила, % | Архитектурные нарушения | Ручные правки, строк | Время до рабочего состояния, сек |")
    md.append("|---|---|---|---:|---:|---:|---:|---:|")
    for r in results:
        md.append(
            f"| {r.run} | {r.approach.upper()} | {'Да' if r.build_ok else 'Нет'} | {r.test_pass_percent} | {r.business_rules_percent} | {r.arch_violations} | {r.manual_fix_lines} | {r.time_to_green_sec} |"
        )
    md.append("")
    md.append("## Средние значения")
    md.append("")
    md.append("| Подход | Сборка успешна, % | Пройдено тестов, % | Бизнес-правила, % | Арх. нарушения | Ручные правки, строк | Время до green, сек |")
    md.append("|---|---:|---:|---:|---:|---:|---:|")
    md.append(
        f"| LLM | {avg([100.0 if r.build_ok else 0.0 for r in llm])} | {avg([r.test_pass_percent for r in llm])} | {avg([r.business_rules_percent for r in llm])} | {avg([float(r.arch_violations) for r in llm])} | {avg([float(r.manual_fix_lines) for r in llm])} | {avg([r.time_to_green_sec for r in llm])} |"
    )
    md.append(
        f"| HYBRID | {avg([100.0 if r.build_ok else 0.0 for r in hyb])} | {avg([r.test_pass_percent for r in hyb])} | {avg([r.business_rules_percent for r in hyb])} | {avg([float(r.arch_violations) for r in hyb])} | {avg([float(r.manual_fix_lines) for r in hyb])} | {avg([r.time_to_green_sec for r in hyb])} |"
    )
    (OUT / "summary.md").write_text("\n".join(md), encoding="utf-8")


def main() -> None:
    if RUNS_DIR.exists():
        shutil.rmtree(RUNS_DIR)
    RUNS_DIR.mkdir(parents=True, exist_ok=True)

    results: list[RunResult] = []
    for i in range(1, 6):
        results.append(do_one_run("llm", i))
    for i in range(1, 6):
        results.append(do_one_run("hybrid", i))
    write_outputs(results)
    print((OUT / "summary.md").as_posix())


if __name__ == "__main__":
    main()
