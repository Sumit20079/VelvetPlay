#!/usr/bin/env python3
"""Rename BitChord to Velvet Play. Idempotent: rerun after every upstream merge.

Kotlin packages (com.music.bitchord), log tags, the Discord application and upstream docs stay as they are.
"""
import re
import subprocess

NAME = "Velvet Play"
REPO = "Sumit20079/VelvetPlay"
APP_ID = "io.github.sumit20079.velvetplay"
STRING = re.compile(r'<(string|plurals|string-array)\s+name="([^"]+)".*?</\1>', re.S)
WORD = re.compile(r"\bBitChord\b")
# Bare "BitChord" is nearly always a log tag. These lines put it in front of a person or name a folder.
SHOWN = re.compile(r'text = "|drawText\(|measureText\(|ifBlank|const val (BRAND|FOLDER|VENDOR)|DIRECTORY_|getDeviceName')


def literal(m):
    # Identifiers such as user agents and thread names take no space; HTTP headers (X-BitChord-) are protocol.
    text = re.sub(r"(?<![\w.-])BitChord(?=[/-])", "VelvetPlay", m.group(0))
    return re.sub(r"(?<![\w.-])BitChord(?!\w)", NAME, text)


def code_line(line):
    if line.lstrip().startswith(("*", "//", "/*")):
        return line
    line = line.replace("kushagrasinghx/BitChord/releases/latest/download", "\0")  # audio models still live there
    if "Based on BitChord" in line or "BitChord/\"" in line:
        return line
    line = line.replace('"TeamBitChord/BitChord", ', "").replace("kushagrasinghx/BitChord", REPO)
    if '"BitChord"' in line:
        line = line.replace('"BitChord"', f'"{NAME}"') if SHOWN.search(line) else line
    elif not re.search(r"\b(TAG|Log)\b|startsWith", line):
        line = re.sub(r'"[^"\n]*"', literal, line)
    return line.replace("\0", "kushagrasinghx/BitChord/releases/latest/download")


def convert(path, text):
    if path.endswith("strings.xml"):
        return STRING.sub(lambda m: WORD.sub(NAME, m.group(0)), text)
    if path == "app/build.gradle.kts":
        text = text.replace('applicationId = "com.music.bitchord"', f'applicationId = "{APP_ID}"')
        text = text.replace('"\\"BitChord-\\""', '"\\"VelvetPlay-\\""')
        return text.replace('?: "https://bitchord-listen-together.onrender.com"', '?: ""')
    # bitchord:// stays: the player addresses every queued song with it.
    text = text.replace('append("bitchord $version', 'append("Velvet Play $version')
    return "".join(map(code_line, text.splitlines(keepends=True)))


def main():
    assert code_line('Log.d("BitChord", "x")') == 'Log.d("BitChord", "x")'
    assert code_line('text = "BitChord",') == f'text = "{NAME}",'
    assert NAME in code_line('"${Environment.DIRECTORY_MOVIES}/BitChord"')
    changed = 0
    for path in subprocess.check_output(["git", "ls-files"], text=True).splitlines():
        ours = path.startswith(("app/src/main/", "shared/src/", "sharedUi/src/")) and "Test/" not in path
        if not (path == "app/build.gradle.kts" or ours and path.endswith((".kt", "strings.xml"))):
            continue
        with open(path, encoding="utf-8", newline="") as f:
            old = f.read()
        new = convert(path, old)
        if new != old:
            changed += 1
            with open(path, "w", encoding="utf-8", newline="") as f:
                f.write(new)
    # Upstream's workflows deploy its server and manage its issues.
    theirs = [w for w in subprocess.check_output(["git", "ls-files", ".github/workflows"], text=True).split() if "velvet" not in w]
    if theirs:
        subprocess.check_call(["git", "rm", "-qf", *theirs])
    print(f"{changed} files changed")


if __name__ == "__main__":
    main()
