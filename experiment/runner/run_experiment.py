"""
Запуск серии экспериментов: эталон (reference), гибрид (scaffold), режим LLM (фиксация промпта + при наличии API вызов).

Примеры:
  python run_experiment.py --project "../request-approval-experiment" --approach reference --runs 1
  python run_experiment.py --project "../request-approval-experiment" --approach hybrid --runs 5 --scaffold-out ../out/hybrid_scratch/run1

DeepSeek (ключ НЕ храните в коде, только в переменных окружения):
  set LLM_BASE_URL=https://api.deepseek.com
  set LLM_MODEL=deepseek-chat
  set DEEPSEEK_API_KEY=ваш_ключ
  python run_experiment.py --project "..." --approach llm --runs 1 --skip-mvn

Переменные окружения можно задать в файле experiment/.env (формат KEY=value, строки с # — комментарии).
  copy experiment\\.env.example experiment\\.env

Проверка API перед экспериментом:
  python ping_llm.py

Результаты: experiment/results/runs.jsonl и отчёт в stdout.
"""
from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from pathlib import Path


def load_env_file(path: Path, *, override: bool = False) -> int:
    """
    Подгружает KEY=value в os.environ.
    Уже заданные в системе переменные не перезаписываются, если override=False.
    Возвращает число присвоенных ключей.
    """
    if not path.is_file():
        return 0
    raw = path.read_text(encoding="utf-8")
    if raw.startswith("\ufeff"):
        raw = raw[1:]
    n = 0
    for raw_line in raw.splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("export "):
            line = line[7:].strip()
        if "=" not in line:
            continue
        key, _, value = line.partition("=")
        key = key.strip()
        value = value.strip()
        if not key:
            continue
        if (value.startswith('"') and value.endswith('"')) or (value.startswith("'") and value.endswith("'")):
            value = value[1:-1]
        if override or key not in os.environ:
            os.environ[key] = value
            n += 1
    return n


def parse_surefire(project: Path) -> tuple[int, int, int]:
    """Возвращает (tests, failures, errors) по XML Surefire."""
    reports = project / "target" / "surefire-reports"
    if not reports.is_dir():
        return 0, 0, 0
    tests = failures = errors = 0
    for xml in reports.glob("TEST-*.xml"):
        try:
            tree = ET.parse(xml)
            root = tree.getroot()
            tests += int(root.attrib.get("tests", 0))
            failures += int(root.attrib.get("failures", 0))
            errors += int(root.attrib.get("errors", 0))
        except (ET.ParseError, ValueError):
            continue
    return tests, failures, errors


def run_maven_test(project: Path, mvn_cmd: str = "mvn") -> tuple[bool, str]:
    start = time.perf_counter()
    mvn = mvn_cmd
    if mvn == "mvn":
        mvn = shutil.which("mvn") or shutil.which("mvn.cmd") or "mvn"
    proc = subprocess.run(
        [mvn, "-B", "test", "-q"],
        cwd=project,
        capture_output=True,
        text=True,
        shell=False,
    )
    elapsed = time.perf_counter() - start
    combined = (proc.stdout or "") + (proc.stderr or "")
    ok = proc.returncode == 0
    return ok, json.dumps({"returncode": proc.returncode, "seconds": round(elapsed, 3), "tail": combined[-4000:]})


def load_prompt(requirements_dir: Path) -> str:
    p = requirements_dir / "llm-text-spec-ru.txt"
    if p.is_file():
        return p.read_text(encoding="utf-8")
    return ""


def resolve_llm_api_key() -> str | None:
    """Ключ: LLM_API_KEY, затем DEEPSEEK_API_KEY, затем OPENAI_API_KEY."""
    return (
        os.environ.get("LLM_API_KEY")
        or os.environ.get("DEEPSEEK_API_KEY")
        or os.environ.get("OPENAI_API_KEY")
    )


def maybe_llm_generate(api_key: str | None, prompt: str, out_dir: Path) -> None:
    if not api_key:
        (out_dir / "LLM_SKIPPED.txt").write_text(
            "Ключ не задан. Укажите один из: LLM_API_KEY, DEEPSEEK_API_KEY, OPENAI_API_KEY.\n"
            "Для DeepSeek задайте также LLM_BASE_URL=https://api.deepseek.com и LLM_MODEL=deepseek-chat (или deepseek-coder).\n",
            encoding="utf-8",
        )
        return
    try:
        import urllib.request

        base = os.environ.get("LLM_BASE_URL", "https://api.openai.com/v1").rstrip("/")
        url = f"{base}/chat/completions"
        model = os.environ.get("LLM_MODEL") or os.environ.get("OPENAI_MODEL") or "gpt-4o-mini"

        body = json.dumps(
            {
                "model": model,
                "temperature": float(os.environ.get("LLM_TEMPERATURE", "0.2")),
                "messages": [
                    {"role": "system", "content": "You are an expert Java Spring Boot engineer."},
                    {"role": "user", "content": prompt},
                ],
            }
        ).encode("utf-8")
        req = urllib.request.Request(
            url,
            data=body,
            headers={
                "Content-Type": "application/json",
                "Authorization": f"Bearer {api_key}",
            },
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=600) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        text = data["choices"][0]["message"]["content"]
        meta = {
            "base_url": base,
            "model": model,
        }
        (out_dir / "llm_request_meta.json").write_text(
            json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8"
        )
        (out_dir / "llm_raw_response.md").write_text(text, encoding="utf-8")
    except Exception as e:
        (out_dir / "LLM_ERROR.txt").write_text(str(e), encoding="utf-8")


def main() -> None:
    exp_root = Path(__file__).resolve().parent.parent
    results_dir = exp_root / "results"
    results_dir.mkdir(parents=True, exist_ok=True)

    ap = argparse.ArgumentParser()
    ap.add_argument("--project", type=Path, required=True, help="Каталог Maven-проекта (request-approval-experiment)")
    ap.add_argument("--approach", choices=("reference", "hybrid", "llm"), required=True)
    ap.add_argument("--runs", type=int, default=1)
    ap.add_argument("--mvn", default="mvn")
    ap.add_argument("--scaffold-out", type=Path, default=None, help="Куда положить scaffold для hybrid")
    ap.add_argument("--skip-mvn", action="store_true")
    ap.add_argument(
        "--env-file",
        type=Path,
        default=None,
        help="Файл с переменными (KEY=value). По умолчанию: experiment/.env, если существует",
    )
    ap.add_argument(
        "--env-override",
        action="store_true",
        help="Перезаписать переменные, уже заданные в системе (иначе .env только дополняет)",
    )
    args = ap.parse_args()

    env_path: Path | None = None
    if args.env_file is not None:
        env_path = args.env_file.resolve()
        if not env_path.is_file():
            print(f"Предупреждение: файл окружения не найден: {env_path}", file=sys.stderr)
            env_path = None
    else:
        default_env = exp_root / ".env"
        if default_env.is_file():
            env_path = default_env

    if env_path is not None:
        loaded = load_env_file(env_path, override=args.env_override)
        if loaded:
            print(f"Из {env_path} загружено переменных: {loaded}", file=sys.stderr)

    project: Path = args.project.resolve()
    requirements_dir = exp_root / "requirements"
    prompt = load_prompt(requirements_dir)

    jsonl_path = results_dir / "runs.jsonl"
    run_id_base = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")

    for i in range(1, args.runs + 1):
        run_id = f"{run_id_base}-{args.approach}-{i}"
        record = {
            "run_id": run_id,
            "approach": args.approach,
            "run_index": i,
            "project": str(project),
            "timestamp_utc": datetime.now(timezone.utc).isoformat(),
            "build_ok": None,
            "tests_total": None,
            "tests_failures": None,
            "tests_errors": None,
            "test_pass_percent": None,
            "mvn_details": None,
            "manual": {
                "business_rules_score_percent": None,
                "architecture_violations": None,
                "manual_edit_lines": None,
                "time_to_green_minutes": None,
                "notes": "",
            },
        }

        out_note = exp_root / "results" / f"run-{run_id}"
        out_note.mkdir(parents=True, exist_ok=True)
        (out_note / "approach.txt").write_text(args.approach, encoding="utf-8")
        (out_note / "llm_prompt_copy.txt").write_text(prompt, encoding="utf-8")

        if args.approach == "llm":
            maybe_llm_generate(resolve_llm_api_key(), prompt, out_note)
        elif args.approach == "hybrid":
            sc = args.scaffold_out or (out_note / "scaffold")
            gen = exp_root / "generator" / "generate_hybrid_scaffold.py"
            subprocess.run(
                [sys.executable, str(gen), "--out", str(sc)],
                check=False,
            )
            (out_note / "hybrid_scaffold_path.txt").write_text(str(sc.resolve()), encoding="utf-8")

        if not args.skip_mvn:
            ok, details = run_maven_test(project, args.mvn)
            record["build_ok"] = ok
            record["mvn_details"] = json.loads(details)
            t, f, e = parse_surefire(project)
            record["tests_total"] = t
            record["tests_failures"] = f
            record["tests_errors"] = e
            if t > 0:
                record["test_pass_percent"] = round(100.0 * (t - f - e) / t, 2)
        else:
            record["build_ok"] = None

        with jsonl_path.open("a", encoding="utf-8") as jf:
            jf.write(json.dumps(record, ensure_ascii=False) + "\n")

        print(json.dumps(record, ensure_ascii=False, indent=2))

    print(f"\nСохранено в {jsonl_path}")


if __name__ == "__main__":
    main()
