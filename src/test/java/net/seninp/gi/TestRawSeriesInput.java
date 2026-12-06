package net.seninp.gi;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import net.seninp.gi.cli.TS2Grammar;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.gi.rulepruner.RulePruner;
import net.seninp.gi.rulepruner.RulePrunerPrinter;
import net.seninp.gi.rulepruner.SampledPoint;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;

/**
 * GI's library entry points that take a raw series hand it to jmotif-sax, which imputes NaN and
 * rejects infinite values from 2.1.0 on (GI-A2-02, GI-A2-11). A series with NaN gives the same
 * results as the same series with each NaN filled by hand with the documented rule: a straight
 * line between the neighbours of a run, the nearest value before the first and after the last
 * valid value.
 */
public class TestRawSeriesInput {

  private static final int W = 30;
  private static final int P = 4;
  private static final int A = 4;
  private static final NumerosityReductionStrategy NR = NumerosityReductionStrategy.EXACT;
  private static final double T = 0.01;

  @Rule
  public TemporaryFolder tmp = new TemporaryFolder();

  private static double[] sine() {
    double[] x = new double[400];
    for (int i = 0; i < x.length; i++) {
      x[i] = Math.sin(i / 5.0);
    }
    return x;
  }

  /**
   * NaN at 100 and 101, at 200 to 219 (long enough that a forward fill gives other SAX words than
   * the line), at 0 to 49 and at 350 to 399.
   */
  private static double[] withNaN() {
    double[] x = sine();
    x[100] = Double.NaN;
    x[101] = Double.NaN;
    for (int i = 200; i < 220; i++) {
      x[i] = Double.NaN;
    }
    for (int i = 0; i < 50; i++) {
      x[i] = Double.NaN;
      x[350 + i] = Double.NaN;
    }
    return x;
  }

  /** Fills x[i0 + 1] to x[i1 - 1] on the line between x[i0] and x[i1]. */
  private static void fillLine(double[] x, int i0, int i1) {
    double x0 = x[i0];
    double x1 = x[i1];
    for (int k = i0 + 1; k < i1; k++) {
      x[k] = x0 + (x1 - x0) * (double) (k - i0) / (double) (i1 - i0);
    }
  }

  /** withNaN() filled by hand, with the expression jmotif-sax, jmotif-R and saxpy use. */
  private static double[] filledByHand() {
    double[] x = sine();
    fillLine(x, 99, 102);
    fillLine(x, 199, 220);
    for (int i = 0; i < 50; i++) {
      x[i] = x[50];
      x[350 + i] = x[349];
    }
    return x;
  }

  private static String dump(GrammarRules rules) {
    StringBuilder sb = new StringBuilder();
    for (GrammarRuleRecord r : rules) {
      sb.append(r.getRuleName()).append(" -> ").append(r.getRuleString()).append(" : ")
          .append(r.getExpandedRuleString()).append(' ').append(r.getOccurrences());
      for (RuleInterval ri : r.getRuleIntervals()) {
        sb.append(" [").append(ri.getStart()).append(", ").append(ri.getEnd()).append(')');
      }
      sb.append('\n');
    }
    return sb.toString();
  }

  @Test
  public void testSequiturImputesNaN() throws Exception {
    double[] x = withNaN();
    double[] copy = x.clone();
    String got = dump(SequiturFactory.series2SequiturRules(x, W, P, A, NR, T));
    assertEquals(dump(SequiturFactory.series2SequiturRules(filledByHand(), W, P, A, NR, T)), got);
    assertArrayEquals("the caller's array is not modified", copy, x, 0.0);
  }

  @Test
  public void testRulePrunerImputesNaN() throws Exception {
    for (GIAlgorithm g : new GIAlgorithm[] { GIAlgorithm.SEQUITUR, GIAlgorithm.REPAIR }) {
      double[] x = withNaN();
      double[] copy = x.clone();
      SampledPoint got = new RulePruner(x).sample(W, P, A, g, NR, T);
      assertFalse(g + ": approxDist " + got.getApproxDist(), Double.isNaN(got.getApproxDist()));
      assertEquals(g.toString(), new RulePruner(filledByHand()).sample(W, P, A, g, NR, T).toString(),
          got.toString());
      assertArrayEquals(g + ": the caller's array is not modified", copy, x, 0.0);
    }
  }

  /**
   * Both CLIs write the same output file for the series with NaN as for the series filled by hand.
   * Each runs in a child JVM, in its own directory, on an input named in.txt, so the output
   * headers match too.
   */
  @Test(timeout = 120000)
  public void testCliOutputOnNaNEqualsFilled() throws Exception {
    String[][] clis = { { TS2Grammar.class.getName(), "-w", "30", "-p", "4", "-a", "4" },
        { RulePrunerPrinter.class.getName(), "-b", "10 30 10 2 4 2 3 4 1" } };
    for (String[] cli : clis) {
      byte[] nan = runCli(withNaN(), cli);
      byte[] filled = runCli(filledByHand(), cli);
      assertTrue(cli[0] + " wrote nothing", filled.length > 0);
      assertEquals(cli[0], new String(filled, StandardCharsets.UTF_8),
          new String(nan, StandardCharsets.UTF_8));
    }
  }

  private byte[] runCli(double[] series, String[] cli) throws Exception {
    File dir = tmp.newFolder();
    List<String> lines = new ArrayList<>();
    for (double v : series) {
      lines.add(Double.toString(v));
    }
    Files.write(new File(dir, "in.txt").toPath(), lines, StandardCharsets.UTF_8);
    String java = System.getProperty("java.home") + File.separator + "bin" + File.separator
        + "java";
    List<String> cmd = new ArrayList<>(Arrays.asList(java, "-cp",
        System.getProperty("java.class.path"), cli[0], "-d", "in.txt", "-o", "out.txt"));
    cmd.addAll(Arrays.asList(cli).subList(1, cli.length));
    ProcessBuilder pb = new ProcessBuilder(cmd).directory(dir)
        .redirectOutput(new File(dir, "stdout.txt")).redirectError(new File(dir, "stderr.txt"));
    Process p = pb.start();
    try {
      assertTrue(cli[0] + " did not exit", p.waitFor(60, TimeUnit.SECONDS));
    }
    finally {
      if (p.isAlive()) {
        p.destroyForcibly();
      }
    }
    assertEquals(cli[0] + " exit code", 0, p.exitValue());
    return Files.readAllBytes(new File(dir, "out.txt").toPath());
  }

  @Test
  public void testInfinityIsRejected() throws Exception {
    for (double inf : new double[] { Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY }) {
      double[] x = sine();
      x[100] = inf;
      String expected = "series must be finite, got " + (inf > 0 ? "Inf" : "-Inf") + " at index 100";
      try {
        SequiturFactory.series2SequiturRules(x, W, P, A, NR, T);
        fail("series2SequiturRules accepted " + inf);
      }
      catch (IllegalArgumentException e) {
        assertEquals(expected, e.getMessage());
      }
      try {
        new RulePruner(x).sample(W, P, A, GIAlgorithm.SEQUITUR, NR, T);
        fail("RulePruner.sample accepted " + inf);
      }
      catch (IllegalArgumentException e) {
        assertEquals(expected, e.getMessage());
      }
    }
  }

  @Test
  public void testAllNaNIsRejected() throws Exception {
    double[] x = new double[400];
    java.util.Arrays.fill(x, Double.NaN);
    try {
      SequiturFactory.series2SequiturRules(x, W, P, A, NR, T);
      fail("series2SequiturRules accepted a series of NaN only");
    }
    catch (IllegalArgumentException e) {
      assertNotEquals(-1, e.getMessage().indexOf("are NaN"));
    }
  }

}
