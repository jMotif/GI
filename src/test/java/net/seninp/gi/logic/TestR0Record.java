package net.seninp.gi.logic;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import net.seninp.gi.repair.RePairFactory;
import net.seninp.gi.repair.RePairGrammar;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * Both algorithms give R0 one occurrence, at 0, one interval [0, n), lengths n and occurrence
 * frequency 1 (ruling 71, GI-A2-12). Before, Sequitur's R0 had no occurrences, and RePair's R0 had
 * no intervals and lengths -1.
 */
public class TestR0Record {

  private static final String ECG0606 = "src/resources/test-data/ecg0606.txt";

  private static void assertR0(String name, GrammarRuleRecord r0, int n) {
    assertEquals(name, 0, r0.getRuleNumber());
    assertEquals(name, "[0]", r0.getOccurrences().toString());
    assertEquals(name, 1, r0.getRuleIntervals().size());
    assertEquals(name, 0, r0.getRuleIntervals().get(0).getStart());
    assertEquals(name, n, r0.getRuleIntervals().get(0).getEnd());
    assertEquals(name, Integer.valueOf(n), r0.getMeanLength());
    assertEquals(name, n + " - " + n, r0.minMaxLengthAsString());
  }

  @Test
  public void sameR0FromBothAlgorithms() throws Exception {
    double[] ts = TSProcessor.readFileColumn(ECG0606, 0, 0);
    for (NumerosityReductionStrategy nr : NumerosityReductionStrategy.values()) {
      SAXRecords sax = new SAXProcessor().ts2saxViaWindow(ts, 100, 5,
          new NormalAlphabet().getCuts(4), nr, 0.01);

      GrammarRules s = SequiturFactory.series2SequiturRules(ts, 100, 5, 4, nr, 0.01);
      assertR0("Sequitur " + nr, s.get(0), ts.length);

      RePairGrammar g = RePairFactory.buildGrammar(sax);
      g.expandRules();
      g.buildIntervals(sax, ts, 100);
      assertR0("RePair " + nr, g.toGrammarRulesData().get(0), ts.length);
    }
  }

  @Test
  public void r0OccurrenceFromStrings() throws Exception {
    String input = "a b a b c a b";
    assertEquals("[0]",
        SequiturFactory.runSequitur(input).toGrammarRulesData().get(0).getOccurrences()
            .toString());
    RePairGrammar g = RePairFactory.buildGrammar(input);
    g.expandRules();
    assertEquals("[0]", g.toGrammarRulesData().get(0).getOccurrences().toString());
  }
}
