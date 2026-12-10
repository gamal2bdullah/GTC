# GTC v7 · the release, in one command.
#
#   make            build, verify and score (what a reader wants)
#   make release    the same, through the script that also bundles and re-proves
#   make verify     verify only, against the tree that is there
#   make clean      delete the output tree
#
# The output directory is configurable: `make ROOT=out`.
ROOT ?= release
PY   ?= python3

.PHONY: all release build verify score shape manifest reproduce clean audit help

all: release

help:
	@echo "make            build + verify + score into $(ROOT)/"
	@echo "make release    ./run_release.sh (adds bundles and the reproduction proof)"
	@echo "make build      tools/build.py only"
	@echo "make verify     tools/verify.py against $(ROOT)/"
	@echo "make score      tools/score.py against $(ROOT)/"
	@echo "make reproduce  rebuild in place and compare every byte"
	@echo "make clean      rm -rf $(ROOT)"

release:
	./run_release.sh $(ROOT)

build:
	$(PY) tools/build.py --root $(ROOT)

shape:
	$(PY) tools/shape_test.py --json $(ROOT)/EVIDENCE/shape_test.json

manifest:
	$(PY) tools/manifest.py --root $(ROOT)

verify:
	$(PY) tools/verify.py --root $(ROOT) --json $(ROOT)/EVIDENCE/verify.json

score:
	$(PY) tools/score.py --root $(ROOT) --json $(ROOT)/EVIDENCE/score.json

audit:
	$(PY) tools/audit_gen.py --root $(ROOT)

reproduce:
	$(PY) tools/reproduce.py --root $(ROOT)

clean:
	rm -rf $(ROOT) RELEASE.sha256
