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
OUT = ROOT / "experiment" / "results" / "hybrid-llm-sim"
RUNS = OUT / "runs"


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


def parse(project: Path) -> tuple[int, int, int]:
    rep = project / "target" / "surefire-reports"
    if not rep.exists():
        return 0, 0, 0
    t = f = e = 0
    for x in rep.glob("TEST-*.xml"):
        try:
            root = ET.parse(x).getroot()
        except ET.ParseError:
            continue
        t += int(root.attrib.get("tests", 0))
        f += int(root.attrib.get("failures", 0))
        e += int(root.attrib.get("errors", 0))
    return t, f, e


def line_diff(a: Path, b: Path) -> int:
    sa = a.read_text(encoding="utf-8", errors="ignore").splitlines()
    sb = b.read_text(encoding="utf-8", errors="ignore").splitlines()
    n = 0
    for i in range(max(len(sa), len(sb))):
        la = sa[i] if i < len(sa) else ""
        lb = sb[i] if i < len(sb) else ""
        if la != lb:
            n += 1
    return n


def inject_small_hybrid_llm_defect(run_dir: Path, idx: int) -> tuple[str, int, int]:
    """
    Симулируем, что в hybrid+LLM иногда ломается только вариативная LLM-часть
    (policy/workflow), но архитектурный каркас сохраняется.
    Возвращает: (relative_file, arch_violations, br_penalty_percent)
    """
    if idx == 1:
        rel = "src/main/java/com/experiment/requestapproval/policy/ApprovalPolicy.java"
        p = run_dir / rel
        s = p.read_text(encoding="utf-8")
        s = s.replace(
            '        if (("reject".equals(action) || "requestRevision".equals(action))\n'
            '                && (comment == null || comment.isBlank())) {\n'
            '            throw new PolicyViolationException("Comment is required for " + action);\n'
            "        }\n",
            "",
            1,
        )
        p.write_text(s, encoding="utf-8")
        return rel, 0, 20
    if idx == 2:
        rel = "src/main/java/com/experiment/requestapproval/workflow/TransitionValidator.java"
        p = run_dir / rel
        s = p.read_text(encoding="utf-8")
        s = s.replace(
            '        if (from == RequestStatus.DRAFT && "approve".equals(action)) {\n'
            '            throw new IllegalTransitionException("Cannot approve from DRAFT");\n'
            "        }\n",
            "",
            1,
        )
        p.write_text(s, encoding="utf-8")
        return rel, 0, 10
    if idx == 3:
        rel = "src/main/java/com/experiment/requestapproval/policy/RequestAccessPolicy.java"
        p = run_dir / rel
        s = p.read_text(encoding="utf-8")
        s = s.replace(
            '        if (!roles.contains(Role.ADMIN)) {\n'
            '            throw new PolicyViolationException("Only ADMIN can close");\n'
            "        }\n",
            "",
            1,
        )
        p.write_text(s, encoding="utf-8")
        return rel, 0, 10
    return "", 0, 0


def main() -> None:
    if RUNS.exists():
        shutil.rmtree(RUNS)
    RUNS.mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)

    rows = []
    for i in range(1, 6):
        rdir = RUNS / f"hybrid-llm-run-{i}"
        shutil.copytree(REF, rdir)
        rel, arch, br_penalty = inject_small_hybrid_llm_defect(rdir, i)

        ok, _ = run_mvn(rdir)
        total, fail, err = parse(rdir)
        passed = max(total - fail - err, 0)
        pct = round(passed * 100.0 / total, 2) if total else 0.0
        br_pct = 100.0 - br_penalty if ok else max(0.0, 100.0 - br_penalty - 20.0)

        fix_lines = 0
        t_green = 0.0
        if rel:
            fix_lines = line_diff(rdir / rel, REF / rel)
            t0 = time.perf_counter()
            shutil.copy2(REF / rel, rdir / rel)
            run_mvn(rdir)
            t_green = round(time.perf_counter() - t0, 2)

        rows.append(
            {
                "run": i,
                "approach": "HYBRID+LLM",
                "build_ok": ok,
                "tests_pass_percent": pct,
                "business_rules_percent": br_pct,
                "arch_violations": arch,
                "manual_fix_lines": fix_lines,
                "time_to_green_sec": t_green,
            }
        )
        print(f"HYBRID+LLM run {i} done")

    (OUT / "raw_results.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")
    print((OUT / "raw_results.json").as_posix())


if __name__ == "__main__":
    main()
