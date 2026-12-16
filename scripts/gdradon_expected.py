#!/usr/bin/env python3
"""Writes what `gdradon cc` reports for GDScript files, one `<name>.gd.expected` per script.

The plugin's tests compare its own analyzer against these files, so they have to be
regenerated whenever a fixture changes:

    pip install "gdtoolkit==4.*"
    python scripts/gdradon_expected.py src/test/resources/fixtures

Each line has gdradon's own format without the colours: `F 12:0 name - A (3)`.
Scripts that gdtoolkit cannot parse get no `.expected` file and are reported on stderr.
"""

import sys
from pathlib import Path

from gdtoolkit.gd2py import convert_code_with_line_mapping
from radon.complexity import cc_rank, cc_visit
from radon.visitors import Function


def expected_lines(code):
    python_code, line_mapping = convert_code_with_line_mapping(code)
    lines = []
    for result in cc_visit(python_code):
        letter = "F" if isinstance(result, Function) else "C"
        position = line_mapping[result.lineno - 1]
        lines.append(
            "{} {}:{} {} - {} ({})".format(
                letter,
                position.line,
                position.column,
                result.name,
                cc_rank(result.complexity),
                result.complexity,
            )
        )
    return lines


def main(roots):
    written = skipped = 0
    for root in roots:
        for path in sorted(Path(root).rglob("*.gd")):
            target = path.with_name(path.name + ".expected")
            try:
                lines = expected_lines(path.read_text(encoding="utf-8"))
            except Exception as exception:  # pylint: disable=broad-except
                print("skipped {}: {}".format(path, str(exception).splitlines()[0]), file=sys.stderr)
                target.unlink(missing_ok=True)
                skipped += 1
                continue
            target.write_text("".join(line + "\n" for line in lines), encoding="utf-8")
            written += 1
    print("{} written, {} skipped".format(written, skipped))


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    main(sys.argv[1:])
