#!/usr/bin/env python3
"""Keeps the shared Maven dependency stage the same in every Java Dockerfile.

The stage between the `# >>> maven-deps` and `# <<< maven-deps` lines of
config/docker/maven-deps.Dockerfile is the source. Every Java service's
Dockerfile carries it verbatim, so BuildKit gives each of them the same
dependency layer, which CI's `deps` job builds once (config/docker/README.md).

    config/docker/maven-deps.py           check: exit 1 on any difference
    config/docker/maven-deps.py --write   copy the source block into each Dockerfile

The check also fails if the source block doesn't COPY exactly the poms of the
root pom's <modules>, since Maven needs all of them to read the reactor, and
if a Dockerfile doesn't COPY the src of every module its service needs at
run time (its in-repo dependencies, transitively, but test-scoped ones): Maven
builds a module whose src is missing as an empty jar, and the image fails only
when it runs.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "config/docker/maven-deps.Dockerfile"
BLOCK = re.compile(r"^# >>> maven-deps.*?^# <<< maven-deps\n", re.M | re.S)


def block(text, where):
    found = BLOCK.findall(text)
    if len(found) != 1:
        sys.exit(f"{where}: expected one '# >>> maven-deps' ... '# <<< maven-deps' block, found {len(found)}")
    return found[0]


def java_dockerfiles():
    return sorted(p for p in ROOT.glob("services/*/Dockerfile") if "mvn " in p.read_text())


def pom_errors(source):
    modules = re.findall(r"<module>([^<]+)</module>", (ROOT / "pom.xml").read_text())
    copied = re.findall(r"^COPY (\S+)/pom\.xml \1/$", source, re.M)
    errors = [f"{SOURCE.relative_to(ROOT)}: no COPY of {m}/pom.xml" for m in modules if m not in copied]
    errors += [f"{SOURCE.relative_to(ROOT)}: COPY of {c}/pom.xml, not a module in pom.xml" for c in copied
               if c not in modules]
    return errors


DEPENDENCY = re.compile(r"<dependency>(.*?)</dependency>", re.S)


def module_dependencies():
    """Each module's in-repo dependencies that aren't test-scoped, by module path."""
    modules = re.findall(r"<module>([^<]+)</module>", (ROOT / "pom.xml").read_text())
    by_artifact = {}
    for module in modules:
        pom = (ROOT / module / "pom.xml").read_text()
        own = re.sub(r"<parent>.*?</parent>", "", pom, flags=re.S)
        by_artifact[re.search(r"<artifactId>([^<]+)</artifactId>", own).group(1)] = module
    needs = {}
    for module in modules:
        pom = (ROOT / module / "pom.xml").read_text()
        needs[module] = [by_artifact[artifact] for body in DEPENDENCY.findall(pom)
                         if (artifact := re.search(r"<artifactId>([^<]+)</artifactId>", body).group(1)) in by_artifact
                         and "<scope>test</scope>" not in body]
    return needs


def source_errors(path, text, needs):
    built = re.search(r"-pl (\S+) -am", text)
    if not built:
        return [f"{path.relative_to(ROOT)}: no 'mvn ... -pl <module> -am' build"]
    wanted, stack = set(), [built.group(1)]
    while stack:
        module = stack.pop()
        if module not in wanted:
            wanted.add(module)
            stack.extend(needs.get(module, []))
    copied = set(re.findall(r"^COPY (\S+)/src \1/src$", text, re.M))
    return [f"{path.relative_to(ROOT)}: no COPY of {module}/src, which {built.group(1)} needs at run time"
            for module in sorted(wanted - copied)]


def main():
    write = sys.argv[1:] == ["--write"]
    source = block(SOURCE.read_text(), SOURCE)
    errors = pom_errors(source)
    needs = module_dependencies()
    for path in java_dockerfiles():
        text = path.read_text()
        errors += source_errors(path, text, needs)
        if block(text, path) == source:
            continue
        if write:
            path.write_text(BLOCK.sub(lambda _: source, text))
            print(f"updated {path.relative_to(ROOT)}")
        else:
            errors.append(f"{path.relative_to(ROOT)}: the maven-deps block differs from {SOURCE.relative_to(ROOT)}"
                          " (run config/docker/maven-deps.py --write)")
    for e in errors:
        print(e, file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
