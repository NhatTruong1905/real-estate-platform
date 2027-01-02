"""Launch locally through WSL on Windows, or natively on Linux/Docker."""

import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from urllib.parse import urlsplit, urlunsplit


ROOT = Path(__file__).resolve().parents[2]


def run_wsl(arguments):
    if not shutil.which("wsl.exe"):
        raise RuntimeError("Ubuntu WSL is required on Windows. Install WSL and a Linux Python venv first.")
    distro = os.getenv("AI_WSL_DISTRO", "Ubuntu")
    interpreter = os.getenv("AI_WSL_PYTHON", "~/.venvs/realestate-ai-dev/bin/python")
    prefix = ["wsl.exe", "--distribution", distro]
    # Probe paths using Linux's stdlib; never import the blocked Windows packages.
    probe = (
        "import json, os, subprocess, sys; "
        "root=subprocess.check_output(['wslpath','-a',sys.argv[1]],text=True).strip(); "
        "python=os.path.expanduser(sys.argv[2]); "
        "print(json.dumps({'root':root,'python':python,'exists':os.access(python,os.X_OK)}))"
    )
    result = subprocess.run(
        [*prefix, "--exec", "python3", "-c", probe, str(ROOT), interpreter],
        capture_output=True, text=True, encoding="utf-8", check=False,
    )
    if result.returncode:
        raise RuntimeError(f"Cannot access WSL distro {distro}. Check: wsl --list --verbose")
    try:
        paths = json.loads(result.stdout)
    except ValueError:
        raise RuntimeError("Cannot read WSL paths. Check the selected distro's Python 3 installation.") from None
    if not paths["exists"]:
        raise RuntimeError(
            f"WSL Python not found: {paths['python']}. In Ubuntu run: "
            "python3 -m venv ~/.venvs/realestate-ai-dev && "
            "~/.venvs/realestate-ai-dev/bin/python -m pip install -r requirements.txt"
        )
    forwarded = [
        f"{key}={os.environ[key]}" for key in
        ("HOST", "PORT", "AI_RELOAD", "PROPERTY_API_URL", "AI_WSL_BACKEND_HOST")
        if key in os.environ
    ]
    print(f"Starting AI in {distro} WSL. Press Ctrl+C to stop.", flush=True)
    command = [
        *prefix, "--cd", paths["root"], "--exec", "env", *forwarded,
        paths["python"], "main.py", "--wsl-host", *arguments,
    ]
    return subprocess.call(command)


def configure_wsl_backend():
    """Only the Windows launcher requests loopback-to-host translation."""
    url = urlsplit(os.getenv("PROPERTY_API_URL", "http://127.0.0.1:8080/api/internal/ai"))
    if url.hostname not in {"localhost", "127.0.0.1"}:
        return
    host = os.getenv("AI_WSL_BACKEND_HOST")
    if not host:
        info = shutil.which("wslinfo")
        if info:
            mode = subprocess.run([info, "--networking-mode"], capture_output=True, text=True)
            if mode.returncode == 0 and mode.stdout.strip() == "mirrored":
                return
        route = subprocess.check_output(["ip", "route", "show", "default"], text=True).split()
        if "via" not in route:
            raise RuntimeError("Cannot find Windows host. Set AI_WSL_BACKEND_HOST or PROPERTY_API_URL.")
        host = route[route.index("via") + 1]
    if ":" in host and not host.startswith("["):
        host = f"[{host}]"
    netloc = f"{host}:{url.port}" if url.port else host
    os.environ["PROPERTY_API_URL"] = urlunsplit(url._replace(netloc=netloc))


def main(arguments=None):
    arguments = list(sys.argv[1:] if arguments is None else arguments)
    parser = argparse.ArgumentParser(description="Run the AI API (Windows: Ubuntu WSL; Linux/Docker: native).")
    parser.add_argument("--host", help="Bind address; defaults to HOST or 127.0.0.1")
    parser.add_argument("--port", type=int, help="Listen port; defaults to PORT or 8000")
    parser.add_argument("--reload", action="store_true", help="Enable development reload (off by default)")
    parser.add_argument("--wsl-host", action="store_true", help=argparse.SUPPRESS)
    args = parser.parse_args(arguments)
    try:
        if sys.platform == "win32":
            return run_wsl(arguments)

        os.chdir(ROOT)
        from dotenv import load_dotenv

        load_dotenv(ROOT / ".env")
        if args.wsl_host:
            configure_wsl_backend()
        port = args.port if args.port is not None else int(os.getenv("PORT", "8000"))
        if not 1 <= port <= 65535:
            raise ValueError("PORT must be between 1 and 65535")
        reload_value = os.getenv("AI_RELOAD", "false").lower()
        if reload_value not in {"true", "false"}:
            raise ValueError("AI_RELOAD must be true or false")
        host = args.host or os.getenv("HOST") or ("0.0.0.0" if args.wsl_host else "127.0.0.1")
        import uvicorn

        uvicorn.run("main:app", host=host, port=port, reload=args.reload or reload_value == "true")
        return 0
    except KeyboardInterrupt:
        return 130
    except (OSError, RuntimeError, ValueError) as exc:
        print(f"AI startup failed: {exc}", file=sys.stderr)
        return 1
