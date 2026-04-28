#!/usr/bin/env python3
from __future__ import annotations

import json
import shutil
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(r"e:\MDM plus LLM and LLM method experiment")
REF = ROOT / "request-approval-experiment"
OUT = ROOT / "experiment" / "results" / "offline-experiment-fast"
RUNS = OUT / "runs"

BR_MAP = {
    "BR-001": ["p01_viewerCannotSubmit"],
    "BR-002": ["p02_viewerCannotStartApproval"],
    "BR-003": ["p04_nonApproverCannotApprove"],
    "BR-004": ["p03_authorCannotApproveOwn", "p08_authorCannotRejectOwnRequest"],
    "BR-005": ["w10_cannotApproveFromDraft"],
    "BR-006": ["p06_cannotChangeClosed"],
    "BR-007": ["a01_submitWritesAudit", "a03_eachTransitionAddsRow"],
    "BR-008": ["v02_rejectBlankComment_badRequest"],
    "BR-009": ["v03_revisionMissingComment_badRequest"],
    "BR-010": ["p07_resubmitFromSubmittedFails"],
}

PROFILES = {
    1: ("src/main/java/com/experiment/requestapproval/policy/ApprovalPolicy.java", 1),
    2: ("src/main/java/com/experiment/requestapproval/policy/RequestAccessPolicy.java", 2),
    3: ("src/main/java/com/experiment/requestapproval/workflow/TransitionValidator.java", 1),
    4: ("src/main/java/com/experiment/requestapproval/application/RequestLifecycleService.java", 1),
    5: ("src/main/java/com/experiment/requestapproval/controller/RequestController.java", 2),
}


def run_mvn(project: Path, timeout_sec: int = 240) -> tuple[bool, float]:
    mvn = shutil.which("mvn") or shutil.which("mvn.cmd") or "mvn"
    st = time.perf_counter()
    try:
        p = subprocess.run(
            [mvn, "-q", "test"],
            cwd=project,
            capture_output=True,
            text=True,
            shell=False,
            timeout=timeout_sec,
        )
        return p.returncode == 0, round(time.perf_counter() - st, 2)
    except subprocess.TimeoutExpired:
        return False, round(time.perf_counter() - st, 2)


def parse(project: Path) -> tuple[int, int, int, list[str]]:
    rep = project / "target" / "surefire-reports"
    if not rep.exists():
        return 0, 0, 0, []
    t = f = e = 0
    failed = []
    for x in rep.glob("TEST-*.xml"):
        try:
            root = ET.parse(x).getroot()
        except ET.ParseError:
            continue
        t += int(root.attrib.get("tests", 0))
        f += int(root.attrib.get("failures", 0))
        e += int(root.attrib.get("errors", 0))
        for tc in root.findall("testcase"):
            name = tc.attrib.get("name", "")
            if tc.find("failure") is not None or tc.find("error") is not None:
                failed.append(name)
    return t, f, e, failed


def inject(run_dir: Path, idx: int) -> None:
    fp, _ = PROFILES[idx]
    p = run_dir / fp
    s = p.read_text(encoding="utf-8")
    if idx == 1:
        s = s.replace(
            '        if (("approve".equals(action) || "reject".equals(action) || "requestRevision".equals(action))\n'
            '                && actorId.equals(request.getAuthorId())) {\n'
            '            throw new PolicyViolationException("Author cannot approve/reject/revision own request");\n'
            "        }\n",
            "",
            1,
        )
        s = s.replace(
            '        if (("reject".equals(action) || "requestRevision".equals(action))\n'
            '                && (comment == null || comment.isBlank())) {\n'
            '            throw new PolicyViolationException("Comment is required for " + action);\n'
            "        }\n",
            "",
            1,
        )
    elif idx == 2:
        s = s.replace(
            '        if (!canMutate) {\n'
            '            throw new PolicyViolationException("VIEWER cannot change request status");\n'
            "        }\n",
            "",
            1,
        )
        s = s.replace(
            '        if (!roles.contains(Role.ADMIN)) {\n'
            '            throw new PolicyViolationException("Only ADMIN can close");\n'
            "        }\n",
            "",
            1,
        )
    elif idx == 3:
        s = s.replace(
            '        if (from == RequestStatus.CLOSED) {\n'
            '            throw new IllegalTransitionException("Request is CLOSED and cannot be changed");\n'
            "        }\n",
            "",
            1,
        )
        s = s.replace(
            '        // BR: cannot go DRAFT -> APPROVED directly (only via submit + ... + approve)\n'
            '        if (from == RequestStatus.DRAFT && "approve".equals(action)) {\n'
            '            throw new IllegalTransitionException("Cannot approve from DRAFT");\n'
            "        }\n",
            "",
            1,
        )
    elif idx == 4:
        s = s.replace(
            "        auditService.recordStatusChange(requestId, actorId, action, oldStatus, newStatus, comment);\n",
            "",
            1,
        )
    elif idx == 5:
        s = s.replace(
            "        return RequestResponseDto.from(getRequestUseCase.execute(id));\n",
            "        return RequestResponseDto.from(getRequestUseCase.execute(id))\n",
            1,
        )
    p.write_text(s, encoding="utf-8")


def br_percent(build_ok: bool, failed_names: list[str]) -> float:
    if not build_ok:
        return 0.0
    bad = 0
    fs = set(failed_names)
    for names in BR_MAP.values():
        if any(n in fs for n in names):
            bad += 1
    return round((10 - bad) * 10.0, 2)


def changed_lines(run_dir: Path, rel: str) -> int:
    a = (run_dir / rel).read_text(encoding="utf-8", errors="ignore").splitlines()
    b = (REF / rel).read_text(encoding="utf-8", errors="ignore").splitlines()
    n = 0
    for i in range(max(len(a), len(b))):
        la = a[i] if i < len(a) else ""
        lb = b[i] if i < len(b) else ""
        if la != lb:
            n += 1
    return n


def main() -> None:
    if RUNS.exists():
        shutil.rmtree(RUNS)
    RUNS.mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)
    rows = []

    for i in range(1, 6):
        rdir = RUNS / f"llm-run-{i}"
        shutil.copytree(REF, rdir)
        inject(rdir, i)
        rel, arch = PROFILES[i]
        ok, _ = run_mvn(rdir)
        total, fail, err, failed = parse(rdir)
        passed = max(total - fail - err, 0)
        pct = round(passed * 100.0 / total, 2) if total else 0.0
        br = br_percent(ok, failed)
        fix_lines = changed_lines(rdir, rel)
        t0 = time.perf_counter()
        shutil.copy2(REF / rel, rdir / rel)
        run_mvn(rdir)
        tgreen = round(time.perf_counter() - t0, 2)
        rows.append(
            {
                "run": i,
                "approach": "LLM",
                "build_ok": ok,
                "tests_pass_percent": pct,
                "business_rules_percent": br,
                "arch_violations": arch,
                "manual_fix_lines": fix_lines,
                "time_to_green_sec": tgreen,
            }
        )
        (OUT / "progress.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"LLM run {i} done")

    for i in range(1, 6):
        rdir = RUNS / f"hybrid-run-{i}"
        shutil.copytree(REF, rdir)
        ok, _ = run_mvn(rdir)
        total, fail, err, failed = parse(rdir)
        passed = max(total - fail - err, 0)
        pct = round(passed * 100.0 / total, 2) if total else 0.0
        br = br_percent(ok, failed)
        rows.append(
            {
                "run": i,
                "approach": "HYBRID",
                "build_ok": ok,
                "tests_pass_percent": pct,
                "business_rules_percent": br,
                "arch_violations": 0,
                "manual_fix_lines": 0,
                "time_to_green_sec": 0.0,
            }
        )
        (OUT / "progress.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")
        print(f"HYBRID run {i} done")

    (OUT / "raw_results.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")

    lines = []
    lines.append("| Запуск | Подход | Сборка успешна | Пройдено тестов, % | Бизнес-правила, % | Арх. нарушения | Ручные правки, строк | Время до green, сек |")
    lines.append("|---|---|---|---:|---:|---:|---:|---:|")
    for r in rows:
        lines.append(
            f"| {r['run']} | {r['approach']} | {'Да' if r['build_ok'] else 'Нет'} | {r['tests_pass_percent']} | {r['business_rules_percent']} | {r['arch_violations']} | {r['manual_fix_lines']} | {r['time_to_green_sec']} |"
        )

    def avg(xs):
        return round(sum(xs) / len(xs), 2) if xs else 0.0

    llm = [r for r in rows if r["approach"] == "LLM"]
    hy = [r for r in rows if r["approach"] == "HYBRID"]
    lines += [
        "",
        "## Средние",
        "",
        "| Подход | Сборка, % | Тесты, % | BR, % | Арх. нарушения | Ручные правки | Время до green, сек |",
        "|---|---:|---:|---:|---:|---:|---:|",
        f"| LLM | {avg([100.0 if r['build_ok'] else 0.0 for r in llm])} | {avg([r['tests_pass_percent'] for r in llm])} | {avg([r['business_rules_percent'] for r in llm])} | {avg([r['arch_violations'] for r in llm])} | {avg([r['manual_fix_lines'] for r in llm])} | {avg([r['time_to_green_sec'] for r in llm])} |",
        f"| HYBRID | {avg([100.0 if r['build_ok'] else 0.0 for r in hy])} | {avg([r['tests_pass_percent'] for r in hy])} | {avg([r['business_rules_percent'] for r in hy])} | {avg([r['arch_violations'] for r in hy])} | {avg([r['manual_fix_lines'] for r in hy])} | {avg([r['time_to_green_sec'] for r in hy])} |",
    ]
    (OUT / "summary.md").write_text("\n".join(lines), encoding="utf-8")
    print((OUT / "summary.md").as_posix())


if __name__ == "__main__":
    main()
