package net.seninp.gi.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import net.seninp.gi.rulepruner.RulePrunerPrinter;

/**
 * Runs each CLI in a child JVM with --threshold 0: stderr must be one Error: line with no
 * stack trace, and the exit code the one the CLI's other parsing errors use. The CLIs call
 * System.exit, so they cannot run in the test JVM.
 */
public class TestCliThresholdExit {

  private static final String MESSAGE = "Error: normalization threshold must be finite and > 0, got 0.0";

  /** The child's exit code and stderr lines. */
  private static final class Result {
    final int exitCode;
    final List<String> stderr;

    Result(int exitCode, List<String> stderr) {
      this.exitCode = exitCode;
      this.stderr = stderr;
    }
  }

  private static Result run(Class<?> mainClass, String... args)
      throws IOException, InterruptedException {
    String java = System.getProperty("java.home") + File.separator + "bin" + File.separator
        + "java";
    List<String> cmd = new ArrayList<>(Arrays.asList(java, "-cp",
        System.getProperty("java.class.path"), mainClass.getName()));
    cmd.addAll(Arrays.asList(args));
    File err = File.createTempFile("cli-threshold", ".err");
    try {
      ProcessBuilder pb = new ProcessBuilder(cmd).redirectError(err)
          .redirectOutput(ProcessBuilder.Redirect.DISCARD);
      // the JVM prints "Picked up ..." on stderr when either is set, and stderr is compared exactly
      pb.environment().remove("JAVA_TOOL_OPTIONS");
      pb.environment().remove("JDK_JAVA_OPTIONS");
      Process p = pb.start();
      try {
        assertTrue(mainClass.getSimpleName() + " did not exit", p.waitFor(60, TimeUnit.SECONDS));
      }
      finally {
        // the child outlives the test when waitFor times out or the test's own timeout
        // interrupts it
        if (p.isAlive()) {
          p.destroyForcibly();
        }
      }
      return new Result(p.exitValue(), Files.readAllLines(err.toPath(), StandardCharsets.UTF_8));
    }
    finally {
      Files.deleteIfExists(err.toPath());
    }
  }

  private static void assertMessageOnly(Result r) {
    assertMessageOnly(r, MESSAGE);
  }

  private static void assertMessageOnly(Result r, String message) {
    assertEquals(String.join("\n", r.stderr), Arrays.asList(message), r.stderr);
  }

  @Test(timeout = 120000)
  public void ts2GrammarPrintsTheMessageAndExits1() throws Exception {
    Result r = run(TS2Grammar.class, "--threshold", "0");
    assertMessageOnly(r);
    assertEquals(1, r.exitCode);
  }

  /** +Infinity gets the same message and exit code as 0; before, both CLIs accepted it. */
  @Test(timeout = 120000)
  public void infinityGetsTheSameMessageAndExitCode() throws Exception {
    String message = "Error: normalization threshold must be finite and > 0, got Infinity";
    Result r = run(TS2Grammar.class, "--threshold", "Infinity");
    assertMessageOnly(r, message);
    assertEquals(1, r.exitCode);
    r = run(RulePrunerPrinter.class, "--threshold", "Infinity");
    assertMessageOnly(r, message);
    assertEquals(255, r.exitCode & 0xFF);
  }

  @Test(timeout = 120000)
  public void rulePrunerPrinterPrintsTheMessageAndExits255() throws Exception {
    Result r = run(RulePrunerPrinter.class, "--threshold", "0");
    assertMessageOnly(r);
    // System.exit(-1): 255 on Linux and macOS, -1 on Windows
    assertEquals(255, r.exitCode & 0xFF);
  }

}
