# GDScript Code Check

A plugin for JetBrains Rider that shows the cyclomatic complexity of GDScript code in the editor,
the way Code Vision shows usages. Every function and inner class gets a hint with its score and rank:

```gdscript
● complexity A (3)
func count_items(kind: String) -> int:
	var total := 0
	for item in inventory:
		if item == kind:
			total += 1
	return total
```

The numbers are the ones `gdradon cc` from [GDScript Toolkit](https://github.com/Scony/godot-gdscript-toolkit)
reports. The plugin computes them itself, so neither Python nor gdtoolkit has to be installed.

## What you get

- **Hints** above functions and inner classes, updated as you type, with a dot in the rank's colour:
  green for A and B, yellow for C and D, red for E and F.
- **Breakdown**: click a hint to list every branch that adds to the score, and pick one to jump to it.
  For a class, the list shows its methods and their scores.
- **Inspection** *GDScript | Function is too complex*: a weak warning on functions above a limit
  (10 by default, which reports rank C and worse). Because it is a regular inspection, *Code | Inspect Code*
  gives a project-wide report.
- **Settings** under *Tools | GDScript Code Check*: show hints for functions, for inner classes, and only
  from a given rank upwards. Whether Code Vision hints appear above or beside the code follows the IDE's
  own Code Vision settings.

GDScript files are recognised by the `.gd` extension, so the plugin works with Rider's bundled Godot
support, with other GDScript plugins, and without any.

## How the score is computed

A function starts at 1. Each of these adds 1:

| Construct | Note |
| --- | --- |
| `if`, `elif` | `else` adds nothing |
| `for`, `while` | |
| `match` | one for the statement itself |
| each `match` branch | the `_` wildcard and guarded branches included |

These add nothing: `and` / `or`, the ternary `x if cond else y`, anything inside a lambda, and property
getters and setters. That is how gdradon behaves: it scores statements only, not expressions.

An inner class scores the average complexity of its methods, plus 1 when it has more than one method.

| Score | Rank | Meaning |
| --- | --- | --- |
| 1 – 5 | A | low risk, simple block |
| 6 – 10 | B | low risk, well structured and stable block |
| 11 – 20 | C | moderate risk, slightly complex block |
| 21 – 30 | D | more than moderate risk, more complex block |
| 31 – 40 | E | high risk, complex block |
| 41+ | F | very high risk, error-prone block |

### Where it differs from gdradon

- gdradon needs a file that parses. The plugin scores whatever it can recognise, so hints stay in place
  while you are in the middle of typing.
- gdradon lists the script's functions, its inner classes and their methods. The plugin also scores classes
  nested inside inner classes, with the same formula.

## Installing

Download the zip from the latest [release](https://github.com/PandaCubGames/GDScript-code-check/releases).
In Rider, open *Settings | Plugins*, click the gear icon, choose *Install Plugin from Disk…* and pick the zip.

To build it yourself instead:

```bash
./gradlew buildPlugin
```

The archive is written to `build/distributions/`.

The plugin supports Rider 2025.3 and later. It only uses the IntelliJ Platform, so it also loads in other
JetBrains IDEs of the same versions.

## Developing

Building needs a JDK 25, because Rider 2026.3 runs on Java 25. The plugin's own bytecode stays at Java 21.

| Command | What it does |
| --- | --- |
| `./gradlew runIde` | Starts Rider with the plugin installed |
| `./gradlew test` | Analyzer tests, including the comparison with gdradon |
| `./gradlew testIdea` | Tests that need a running IDE: hints, inspection, settings |
| `./gradlew check` | Both of the above |
| `./gradlew verifyPlugin` | JetBrains Plugin Verifier against the oldest and newest supported Rider |
| `./gradlew buildPlugin` | Builds the installable zip |

The IDE tests run in IntelliJ IDEA rather than Rider: Rider cannot open a project in tests without a .NET
solution behind it, and the plugin uses nothing Rider-specific.

### Continuous integration

Every push to `main` and every pull request runs `./gradlew check buildPlugin` on GitHub Actions
(`.github/workflows/build.yml`) and keeps the zip as a build artifact.

[Gitleaks](https://github.com/gitleaks/gitleaks) (`.github/workflows/gitleaks.yml`) checks the commits of
every push and pull request for secrets committed by accident, and the whole history once a week.

### Releasing

Push a tag that starts with `v`; the tag is the version of the plugin:

```bash
git tag v0.2.0
```

```bash
git push origin v0.2.0
```

`.github/workflows/release.yml` then runs the tests, builds `gdscript-code-check-0.2.0.zip` and publishes a
GitHub release with the zip attached. The release notes are written automatically: GitHub's summary of the
merged pull requests, followed by the list of commits since the previous tag. A tag with a hyphen, such as
`v1.0.0-beta1`, is published as a pre-release.

### Layout

- `analysis/` – the scorer. Plain Kotlin with no IDE dependencies: a lexer that splits a script into
  logical lines, and an indentation-driven parser that finds functions, classes and branches.
- `codevision/` – the hints and the breakdown popup.
- `inspection/` – the complexity warning.
- `settings/` – the settings page and its stored state.

### Keeping in step with gdradon

`src/test/resources/fixtures` holds GDScript files next to `.expected` files containing what the real
`gdradon cc` printed for them. `GdradonParityTest` fails when the plugin disagrees. After changing or
adding a fixture, regenerate the expected output:

```bash
pip install "gdtoolkit==4.*"
```

```bash
python scripts/gdradon_expected.py src/test/resources/fixtures
```

To compare over any other set of scripts, generate `.expected` files for them the same way and point the
test at the directory:

```bash
./gradlew test -Pgdcodecheck.fixtures=/path/to/scripts
```
