package net.seninp.gi.rulepruner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.gi.repair.RePairFactory;
import net.seninp.gi.repair.RePairGrammar;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * RulePrunerFactory.performPruning returns new records and leaves the caller's grammar unchanged
 * (ruling 70, GI-A2-09). Before, it wrote the pruned rule strings into the input's records: on
 * ecg0606 (Sequitur, window 100, PAA 5, alphabet 4, EXACT) the input's grammar size went from 1,775
 * to 4,117 bytes and its R0 from 202 to 650 tokens.
 */
public class TestPruningKeepsInput {

  private static final String ECG0606 = "src/resources/test-data/ecg0606.txt";

  /** Everything a caller can read from a record, intervals included. */
  private static List<String> snapshot(GrammarRules rules) {
    List<String> res = new ArrayList<String>();
    for (GrammarRuleRecord r : rules) {
      res.add(r.getRuleName() + " " + r.getRuleString() + " | " + r.getExpandedRuleString() + " | "
          + r.getOccurrences() + " | " + r.getRuleIntervals() + " | " + r.getMeanLength() + " "
          + r.minMaxLengthAsString() + " " + r.getRuleUseFrequency() + " " + r.getRuleLevel()
          + " " + r.getRuleYield());
    }
    return res;
  }

  private static void check(double[] ts, GrammarRules rules) {
    List<String> before = snapshot(rules);
    GrammarRules pruned = RulePrunerFactory.performPruning(ts, rules);
    assertEquals(before, snapshot(rules));
    for (GrammarRuleRecord r : pruned) {
      assertNotSame(r.getRuleName(), rules.get(r.getRuleNumber()), r);
    }
    // pruning the same grammar twice gives the same result
    assertEquals(snapshot(pruned), snapshot(RulePrunerFactory.performPruning(ts, rules)));
  }

  @Test
  public void sequiturInputUnchanged() throws Exception {
    double[] ts = TSProcessor.readFileColumn(ECG0606, 0, 0);
    SAXRecords sax = new SAXProcessor().ts2saxViaWindow(ts, 100, 5,
        new NormalAlphabet().getCuts(4), NumerosityReductionStrategy.EXACT, 0.01);
    GrammarRules rules = SequiturFactory.runSequitur(sax.getSAXString(" ")).toGrammarRulesData();
    SequiturFactory.updateRuleIntervals(rules, sax, true, ts, 100, 5);
    int size = RulePrunerFactory.computeGrammarSize(rules, 5);
    check(ts, rules);
    assertEquals(size, RulePrunerFactory.computeGrammarSize(rules, 5).intValue());
  }

  @Test
  public void rePairInputUnchanged() throws Exception {
    double[] ts = TSProcessor.readFileColumn(ECG0606, 0, 0);
    SAXRecords sax = new SAXProcessor().ts2saxViaWindow(ts, 100, 5,
        new NormalAlphabet().getCuts(4), NumerosityReductionStrategy.EXACT, 0.01);
    RePairGrammar g = RePairFactory.buildGrammar(sax);
    g.expandRules();
    g.buildIntervals(sax, ts, 100);
    check(ts, g.toGrammarRulesData());
  }

  @Test
  public void copyIsIndependent() {
    GrammarRuleRecord r = new GrammarRuleRecord();
    r.setRuleNumber(3);
    r.setRuleString("R1 a ");
    r.setOccurrences(new int[] { 2, 7 });
    ArrayList<RuleInterval> intervals = new ArrayList<>();
    intervals.add(new RuleInterval(3, 4, 9, 0.5));
    r.setRuleIntervals(intervals);
    r.setMinMaxLength(new int[] { 5, 5 });
    GrammarRuleRecord c = new GrammarRuleRecord(r);
    c.setRuleString("x");
    c.getOccurrences().add(11);
    c.getRuleIntervals().get(0).setEnd(10);
    c.getRuleIntervals().clear();
    assertEquals("R1 a ", r.getRuleString());
    assertEquals("[2, 7]", r.getOccurrences().toString());
    assertEquals(1, r.getRuleIntervals().size());
    assertEquals(9, r.getRuleIntervals().get(0).getEnd());
    assertEquals("5 - 5", new GrammarRuleRecord(r).minMaxLengthAsString());
  }
}
