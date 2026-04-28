#!/usr/bin/env python3
"""
Быстрая проверка: LLM API отвечает (DeepSeek / OpenAI-совместимый chat/completions).

Читает experiment/.env (если есть), затем шлёт один короткий запрос.

  python ping_llm.py
  python ping_llm.py --env-file "E:\\path\\.env"
"""
from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

# Тот же каталог, что и run_experiment.py
_RUNNER = Path(__file__).resolve().parent
if str(_RUNNER) not in sys.path:
    sys.path.insert(0, str(_RUNNER))

from run_experiment import load_env_file, resolve_llm_api_key  # noqa: E402


def main() -> int:
    ap = argparse.ArgumentParser(description="Ping LLM API (smoke test)")
    ap.add_argument("--env-file", type=Path, default=None)
    ap.add_argument("--env-override", action="store_true")
    args = ap.parse_args()

    exp_root = _RUNNER.parent
    if args.env_file is not None:
        env_path = args.env_file.resolve()
        if not env_path.is_file():
            print(f"Файл не найден: {env_path}", file=sys.stderr)
            return 2
        load_env_file(env_path, override=args.env_override)
    else:
        default = exp_root / ".env"
        if default.is_file():
            n = load_env_file(default, override=args.env_override)
            print(f"[ok] Загружено из {default}: {n} переменных", file=sys.stderr)
        else:
            print(f"[info] Нет {default}, используем только переменные окружения ОС", file=sys.stderr)

    key = resolve_llm_api_key()
    if not key:
        print("[fail] Нет API-ключа (DEEPSEEK_API_KEY / LLM_API_KEY / OPENAI_API_KEY)", file=sys.stderr)
        return 1

    base = os.environ.get("LLM_BASE_URL", "https://api.deepseek.com").rstrip("/")
    model = os.environ.get("LLM_MODEL", "deepseek-chat")
    url = f"{base}/chat/completions"

    body = json.dumps(
        {
            "model": model,
            "messages": [
                {"role": "user", "content": 'Ответь одним словом: "pong".'},
            ],
            "max_tokens": 16,
            "temperature": 0,
        }
    ).encode("utf-8")

    req = urllib.request.Request(
        url,
        data=body,
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {key}",
        },
        method="POST",
    )

    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            data = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        err = e.read().decode("utf-8", errors="replace")
        if e.code == 401:
            print(f"[fail] HTTP 401 — неверный или просроченный API-ключ.\n{err[:800]}", file=sys.stderr)
        elif e.code == 402:
            print(
                f"[warn] HTTP 402 — API доступен, ключ принят, но на аккаунте нет средств (Insufficient Balance).\n{err[:800]}",
                file=sys.stderr,
            )
            return 2
        else:
            print(f"[fail] HTTP {e.code} {url}\n{err[:2000]}", file=sys.stderr)
        return 1
    except urllib.error.URLError as e:
        print(f"[fail] Сеть: {e}", file=sys.stderr)
        return 1

    try:
        text = data["choices"][0]["message"]["content"].strip()
    except (KeyError, IndexError, TypeError):
        print(f"[fail] Неожиданный JSON: {json.dumps(data, ensure_ascii=False)[:500]}", file=sys.stderr)
        return 1

    print(f"[ok] endpoint={base} model={model}")
    print(f"[ok] ответ модели: {text!r}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
