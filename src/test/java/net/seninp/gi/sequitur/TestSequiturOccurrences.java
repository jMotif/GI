package net.seninp.gi.sequitur;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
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
 *
 * <p>
 * And a rule lists every position at which it appears in the expanded parse tree, including its
 * copies inside other rules (ruling 23, GI-A2-01). Before, a rule formed inside another rule's body
 * listed only the copies substituted while it was formed: 'a a b a a b a a' gave R2 = 'a a' at
 * [3, 6], not [0, 3, 6].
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

  /** The parse-tree occurrences of every rule but R0, found by walking R0's rule string. */
  private static Map<Integer, List<Integer>> treeOccurrences(GrammarRules rules) {
    Map<Integer, List<Integer>> occ = new TreeMap<Integer, List<Integer>>();
    for (GrammarRuleRecord r : rules) {
      occ.put(r.getRuleNumber(), new ArrayList<Integer>());
    }
    walk(0, 0, rules, occ);
    occ.remove(0);
    return occ;
  }

  private static int walk(int rule, int start, GrammarRules rules,
      Map<Integer, List<Integer>> occ) {
    int pos = start;
    for (String t : rules.get(rule).getRuleString().trim().split("\\s+")) {
      if (t.startsWith("R")) {
        int id = Integer.parseInt(t.substring(1));
        occ.get(id).add(pos);
        pos = walk(id, pos, rules, occ);
      }
      else if (!t.isEmpty()) {
        pos++;
      }
    }
    return pos;
  }

  /** Rules whose occurrence list differs from the parse tree's, with both lists. */
  private static List<String> treeMismatches(String input) throws Exception {
    GrammarRules rules = SequiturFactory.runSequitur(input).toGrammarRulesData();
    Map<Integer, List<Integer>> tree = treeOccurrences(rules);
    List<String> res = new ArrayList<String>();
    for (GrammarRuleRecord r : rules) {
      if (r.getRuleNumber() != 0 && !tree.get(r.getRuleNumber()).equals(r.getOccurrences())) {
        res.add("'" + input + "' " + r.getRuleName() + " " + r.getOccurrences() + " tree "
            + tree.get(r.getRuleNumber()));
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
    // Before GI#37 R3 listed [0, 10]; before ruling 23 [6, 10], missing its copy inside R2 at 2.
    String input = "a b a b b b a b b b a b b";
    GrammarRules rules = SequiturFactory.runSequitur(input).toGrammarRulesData();
    assertEquals("R1 R2 R2 R3", rules.get(0).getRuleString().trim());
    assertEquals("a b b", rules.get(3).getExpandedRuleString().trim());
    assertEquals("[2, 6, 10]", rules.get(3).getOccurrences().toString());
    assertEquals(new ArrayList<String>(), violations(input));
    assertEquals(new ArrayList<String>(), treeMismatches(input));
  }

  @Test
  public void nestedRuleListsEveryCopy() throws Exception {
    // R0 -> R1 R1 R2, R1 -> R2 b, R2 -> a a: R2 occurs inside both copies of R1 and at the end
    GrammarRules rules = SequiturFactory.runSequitur("a a b a a b a a").toGrammarRulesData();
    assertEquals("R1 R1 R2", rules.get(0).getRuleString().trim());
    assertEquals("R2 b", rules.get(1).getRuleString().trim());
    assertEquals("a a", rules.get(2).getRuleString().trim());
    assertEquals("[0, 3]", rules.get(1).getOccurrences().toString());
    assertEquals("[0, 3, 6]", rules.get(2).getOccurrences().toString());
  }

  @Test
  public void allShortStringsMatchParseTree() throws Exception {
    // every string over {a, b, c} of length 2 to 10; before ruling 23, 1,398 of them (the first
    // at length 8) had a rule with occurrences missing
    String[] alphabet = { "a", "b", "c" };
    List<String> bad = new ArrayList<String>();
    for (int len = 2; len <= 10; len++) {
      int n = (int) Math.pow(alphabet.length, len);
      String[] tokens = new String[len];
      for (int code = 0; code < n; code++) {
        int c = code;
        for (int i = 0; i < len; i++) {
          tokens[i] = alphabet[c % alphabet.length];
          c /= alphabet.length;
        }
        String input = String.join(" ", tokens);
        bad.addAll(treeMismatches(input));
        bad.addAll(violations(input));
      }
    }
    assertEquals(new ArrayList<String>(), bad);
  }

  @Test
  public void ecg0606AllReductions() throws Exception {
    double[] ts = TSProcessor.readFileColumn(ECG0606, 0, 0);
    for (NumerosityReductionStrategy nr : NumerosityReductionStrategy.values()) {
      for (int w : new int[] { 60, 100, 150 }) {
        String s = sax(ts, w, w == 150 ? 6 : 4, 4, nr);
        assertEquals("ecg0606 w" + w + " " + nr, new ArrayList<String>(), violations(s));
        assertEquals("ecg0606 w" + w + " " + nr, new ArrayList<String>(), treeMismatches(s));
      }
    }
  }

  @Test
  public void seededWalksAllReductions() throws Exception {
    int[][] cases = { { 1, 1100, 27, 4, 4 }, { 9, 1900, 23, 4, 3 }, { 12, 2200, 44, 3, 3 } };
    for (int[] c : cases) {
      double[] ts = walk(c[0], c[1]);
      for (NumerosityReductionStrategy nr : NumerosityReductionStrategy.values()) {
        String s = sax(ts, c[2], c[3], c[4], nr);
        assertEquals("walk seed " + c[0] + " " + nr, new ArrayList<String>(), violations(s));
        assertEquals("walk seed " + c[0] + " " + nr, new ArrayList<String>(), treeMismatches(s));
      }
    }
  }
}
