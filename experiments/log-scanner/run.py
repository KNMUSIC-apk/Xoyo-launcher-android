#!/usr/bin/env python3
"""Opt-in host experiment. Generates synthetic data; does not access real logs."""
import pathlib
import re
import shutil
import statistics
import subprocess
import sys
import tempfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[1]
PARSER = ROOT / 'ZalithLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/game/elements/log_parser'
ROUNDS = 5
ITERATIONS = 25


def run(cmd, **kw):
    return subprocess.run([str(c) for c in cmd], check=True, text=True, **kw)


def main():
    for tool in ('rustc', 'kotlinc', 'java'):
        if not shutil.which(tool):
            sys.exit(f'Missing {tool}; install Rust, Kotlin compiler and Java 17+.')
    with tempfile.TemporaryDirectory(prefix='xoyo-log-bench-') as temp:
        tmp = pathlib.Path(temp)
        # Generate the minimal non-Compose rule declarations from the real rule file.
        # Parsing the actual identifiers prevents a second hand-maintained Kotlin rule set.
        rules = (PARSER / 'LogLevelRule.kt').read_text(encoding='utf-8')
        found = re.findall(r'val (INFO|ERROR|DEBUG|WARN) = LogLevelRule\(\s*identifiers = listOf\(([^)]*)\)', rules)
        if len(found) != 4:
            sys.exit('Cannot extract exactly four level rule declarations; update this experiment.')
        stub = tmp / 'Rules.kt'
        stub.write_text('package com.movtery.zalithlauncher.ui.screens.game.elements.log_parser\n'
                        'data class LogLevelRule(val identifiers: List<String>)\n' +
                        '\n'.join(f'val {name} = LogLevelRule(listOf({ids}))' for name, ids in found) + '\n', encoding='utf-8')
        rust = tmp / 'scanner'
        jar = tmp / 'scanner.jar'
        run(['rustc', '-O', HERE / 'level_scanner.rs', '-o', rust])
        run(['rustc', '--test', HERE / 'level_scanner.rs', '-o', tmp / 'rust-tests'])
        run([tmp / 'rust-tests'])
        run(['kotlinc', PARSER / 'LogParseCore.kt', stub, HERE / 'LevelScanner.kt', '-include-runtime', '-d', jar])
        # No user data, tokens, world names or device identifiers are used.
        examples = [
            '[12:30:00] [Render thread/INFO]: Loading world\n',
            '[12:30:01] [Server thread/WARN]: Something is slow\n',
            'java.lang.Exception: synthetic error\n    at demo.Main.run(Main.java:10)\n',
            'DEBUG Info Error Warn INFO42 _WARN xERROR DEBUG! INFO\n',
            'https://example.invalid/ERROR "WARN" /INFO\\Debug\n',
            'INFO', '', 'a' * 2048 + ' WARN!\n',
        ]
        # Separator avoids silently merging adjacent sample lines.
        text = '\n'.join(examples * 500)
        corpus = tmp / 'synthetic-ascii.log'
        corpus.write_text(text, encoding='ascii')
        cmds = {'Kotlin': ['java', '-jar', jar], 'Rust': [rust]}
        outputs = {}
        for name, cmd in cmds.items():
            outputs[name] = run(cmd + [corpus, 'verify', '1'], capture_output=True).stdout
        if outputs['Kotlin'] != outputs['Rust']:
            sys.exit('FAIL: token positions/values differ; benchmark aborted.')
        unicode_file = tmp / 'unicode.log'
        unicode_file.write_text('INFO tiếng Việt 🐈\n', encoding='utf-8')
        for name, cmd in cmds.items():
            result = subprocess.run([str(c) for c in cmd + [unicode_file, 'verify', '1']], capture_output=True)
            if result.returncode == 0:
                sys.exit(f'FAIL: {name} unexpectedly accepted non-ASCII input.')
        print(f'PASS: {len(outputs["Rust"].splitlines())} matching token spans on {len(text)} ASCII bytes; non-ASCII rejected by both.')
        print(f'Host-only scanner benchmark: {ROUNDS} rounds x {ITERATIONS} iterations, 10 warmups per process.')
        print('Excludes file I/O, process startup, JNI, Compose, Android, and full highlighter behavior.')
        medians = {}
        expected_result = None
        for name, cmd in cmds.items():
            times = []
            for _ in range(ROUNDS):
                elapsed, count, checksum = map(int, run(cmd + [corpus, 'bench', str(ITERATIONS)], capture_output=True).stdout.split())
                result = (count, checksum)
                if expected_result is None:
                    expected_result = result
                elif result != expected_result:
                    sys.exit(f'FAIL: benchmark result differs: {name} {result} != {expected_result}')
                times.append(elapsed / ITERATIONS / 1_000_000)
            medians[name] = statistics.median(times)
            print(f'{name}: median {medians[name]:.3f} ms/scan; rounds: ' + ', '.join(f'{t:.3f}' for t in times))
        print(f'Rust/Kotlin median ratio: {medians["Rust"] / medians["Kotlin"]:.3f}')
        print('Do not infer Android or end-to-end speedup from this host microbenchmark.')


if __name__ == '__main__':
    main()
