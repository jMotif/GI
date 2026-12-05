package net.seninp.gi.sequitur;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;

/**
 * Every occurrence a Sequitur rule lists must start that rule's words in the input (GI#37). Before
 * the fix, a rule could list token 0 where its words do not occur.
 */
public class TestSequiturOccurrences {

  private static final String ECG0606 = "src/resources/test-data/ecg0606.txt";

  /** Lists each occurrence whose input words differ from the rule's expanded words. */
  private static List<String> violations(String input) throws Exception {
    String[] words = input.trim().split("\\s+");
    GrammarRules rules = SequiturFactory.runSequitur(input).toGrammarRulesData();
    List<String> res = new ArrayList<String>();
    for (GrammarRuleRecord r : rules) {
      if (r.getRuleNumber() == 0) {
        continue;
      }
      String[] expansion = r.getExpandedRuleString().trim().split("\\s+");
      for (int o : r.getOccurrences()) {
        boolean ok = o >= 0 && o + expansion.length <= words.length;
        for (int k = 0; ok && k < expansion.length; k++) {
          ok = words[o + k].equals(expansion[k]);
        }
        if (!ok) {
          res.add(r.getRuleName() + " '" + r.getExpandedRuleString().trim() + "' at " + o);
        }
      }
    }
    return res;
  }

  private static String sax(double[] ts, int w, int p, int a, NumerosityReductionStrategy nr)
      throws Exception {
    return new SAXProcessor()
        .ts2saxViaWindow(ts, w, p, new NormalAlphabet().getCuts(a), nr, 0.01).getSAXString(" ");
  }

  private static double[] walk(long seed, int n) {
    Random r = new Random(seed);
    double[] x = new double[n];
    double v = 0;
    for (int i = 0; i < n; i++) {
      v += r.nextGaussian();
      x[i] = v;
    }
    return x;
  }

  @Test
  public void pinnedSmallCase() throws Exception {
    // R0 -> R1 R2 R2 R3, R2 -> R3 b, R3 -> R1 b = 'a b b'; token 0 starts 'a b a'.
    // Before the fix R3 listed [0, 10].
    String input = "a b a b b b a b b b a b b";
    GrammarRules rules = SequiturFactory.runSequitur(input).toGrammarRulesData();
    assertEquals("R1 R2 R2 R3", rules.get(0).getRuleString().trim());
    assertEquals("a b b", rules.get(3).getExpandedRuleString().trim());
    assertEquals("[6, 10]", rules.get(3).getOccurrences().toString());
    assertEquals(new ArrayList<String>(), violations(input));
  }

  @Test
  public void ecg0606AllReductions() throws Exception {
    double[] ts = TSProcessor.readFileColumn(ECG0606, 0, 0);
    for (NumerosityReductionStrategy nr : NumerosityReductionStrategy.values()) {
      assertEquals("ecg0606 w60 p4 a4 " + nr, new ArrayList<String>(),
          violations(sax(ts, 60, 4, 4, nr)));
      assertEquals("ecg0606 w100 p4 a4 " + nr, new ArrayList<String>(),
          violations(sax(ts, 100, 4, 4, nr)));
    }
  }

  @Test
  public void seededWalksAllReductions() throws Exception {
    int[][] cases = { { 1, 1100, 27, 4, 4 }, { 9, 1900, 23, 4, 3 }, { 12, 2200, 44, 3, 3 } };
    for (int[] c : cases) {
      double[] ts = walk(c[0], c[1]);
      for (NumerosityReductionStrategy nr : NumerosityReductionStrategy.values()) {
        assertEquals("walk seed " + c[0] + " " + nr, new ArrayList<String>(),
            violations(sax(ts, c[2], c[3], c[4], nr)));
      }
    }
  }
}
