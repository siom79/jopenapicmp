#!/usr/bin/env python3
"""Prepares the *.md files for a release and commits the result.

* Replaces the version of the last release with the new one.
* Sets the release date in ReleaseNotes.md.
"""

import argparse
import datetime
import re
import subprocess
import sys
from pathlib import Path

TAG_PREFIX = "jopenapicmp-base-"
RELEASE_NOTES = Path("src/site/markdown/ReleaseNotes.md")


def git(*args):
	return subprocess.run(["git", *args], check=True, stdout=subprocess.PIPE, text=True).stdout.strip()


def parse_cli():
	parser = argparse.ArgumentParser(description="Prepares the *.md files for a release and commits the result.")
	parser.add_argument("-r", "--release-version", required=True, help="version to release, e.g. 0.0.5")
	parser.add_argument("-o", "--old-version", help="version of the last release (default: taken from the last tag)")
	args = parser.parse_args()
	if not re.fullmatch(r"\d+\.\d+\.\d+", args.release_version):
		parser.error("the release version must have the form x.y.z")
	return args


def last_released_version():
	return git("describe", "--tags", "--abbrev=0", "--match", TAG_PREFIX + "*")[len(TAG_PREFIX):]


def date_release_notes(release_version):
	content = RELEASE_NOTES.read_text(encoding="utf-8")
	heading = release_version + " (unreleased)"
	if heading not in content.splitlines():
		sys.exit("Missing heading '" + heading + "' in " + str(RELEASE_NOTES) + ".")
	dated = release_version + " (" + datetime.date.today().isoformat() + ")"
	RELEASE_NOTES.write_text(content.replace(heading, dated, 1), encoding="utf-8")
	print("Set release date in " + str(RELEASE_NOTES) + ".")


def replace_old_version(old_version, release_version):
	pattern = re.compile(r"(?<![\d.])" + re.escape(old_version) + r"(?!\.?\d)")
	for name in git("ls-files", "*.md").splitlines():
		path = Path(name)
		if path == RELEASE_NOTES:
			continue
		content = path.read_text(encoding="utf-8")
		replaced = pattern.sub(release_version, content)
		if replaced != content:
			path.write_text(replaced, encoding="utf-8")
			print("Replaced " + old_version + " with " + release_version + " in " + name + ".")


def main():
	args = parse_cli()
	old_version = args.old_version or last_released_version()
	date_release_notes(args.release_version)
	replace_old_version(old_version, args.release_version)
	git("commit", "-m", "upgraded version in *.md files to " + args.release_version, "--", "*.md")


if __name__ == "__main__":
	main()
