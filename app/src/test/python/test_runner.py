"""Host-side tests for runner.py: python3 -m unittest discover -s app/src/test/python"""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "main", "python"))
import runner  # noqa: E402


class Sink:
    def __init__(self):
        self.parts = {0: [], 1: []}

    def write(self, stream, text):
        self.parts[stream].append(text)

    def text(self, stream=0):
        return "".join(self.parts[stream])


class Source:
    """Stands in for InputChannel: readLine() returns the next line, then None."""

    def __init__(self, *lines):
        self.lines = list(lines)
        self.reads = 0

    def readLine(self):
        self.reads += 1
        return self.lines.pop(0) if self.lines else None


class RunnerTest(unittest.TestCase):
    def run_code(self, code, source=None):
        sink = Sink()
        with tempfile.TemporaryDirectory() as workdir:
            rc = runner.run(code, "main.py", workdir, sink, source)
        return rc, sink.text(0), sink.text(1)

    def test_input_prints_prompt_and_returns_line(self):
        rc, out, err = self.run_code("print('got', input('name? '))", Source("Asif"))
        self.assertEqual((0, "name? got Asif\n", ""), (rc, out, err))

    def test_empty_line_is_an_empty_string_not_eof(self):
        rc, out, _ = self.run_code("print(repr(input()))", Source(""))
        self.assertEqual((0, "''\n"), (rc, out))

    def test_end_of_input_raises_eoferror(self):
        rc, _, err = self.run_code("input()", Source())
        self.assertEqual(1, rc)
        self.assertIn("EOFError", err)

    def test_without_source_input_raises_eoferror(self):
        rc, _, err = self.run_code("input()")
        self.assertEqual(1, rc)
        self.assertIn("EOFError", err)

    def test_stdin_iteration_and_read(self):
        code = "import sys\nfor line in sys.stdin:\n    print(line.strip().upper())"
        self.assertEqual("A\nB\n", self.run_code(code, Source("a", "b"))[1])
        code = "import sys\nprint(repr(sys.stdin.read()))"
        self.assertEqual("'a\\nb\\n'\n", self.run_code(code, Source("a", "b"))[1])

    def test_partial_reads_do_not_ask_twice(self):
        source = Source("xyz")
        code = "import sys\nprint(sys.stdin.read(1), sys.stdin.readline().strip())"
        self.assertEqual("x yz\n", self.run_code(code, source)[1])
        self.assertEqual(1, source.reads)

    def test_streams_are_restored(self):
        before = (sys.stdout, sys.stdin, os.getcwd())
        self.run_code("print(1)", Source())
        self.assertEqual(before, (sys.stdout, sys.stdin, os.getcwd()))

    def test_samples_run(self):
        samples = os.path.join(os.path.dirname(__file__), "..", "..", "main", "assets", "samples")
        answers = {"greeting.py": ("A", "30"), "guessing_game.py": tuple(str(n) for n in range(1, 101))}
        for folder, _, names in os.walk(samples):
            for name in names:
                if not name.endswith(".py") or name == "shapes.py":
                    continue
                with open(os.path.join(folder, name), encoding="utf-8") as f:
                    code = f.read()
                sink = Sink()
                with tempfile.TemporaryDirectory() as workdir:
                    if name == "main.py":
                        with open(os.path.join(folder, "shapes.py"), encoding="utf-8") as src, \
                                open(os.path.join(workdir, "shapes.py"), "w", encoding="utf-8") as dst:
                            dst.write(src.read())
                    rc = runner.run(code, name, workdir, sink, Source(*answers.get(name, ())))
                self.assertEqual((0, ""), (rc, sink.text(1)), name)


if __name__ == "__main__":
    unittest.main()
