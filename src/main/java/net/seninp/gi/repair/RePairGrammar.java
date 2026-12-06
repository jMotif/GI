package net.seninp.gi.repair;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.concurrent.atomic.AtomicInteger;
import net.seninp.gi.logic.GIUtils;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * A repair grammar container.
 * 
 * @author psenin
 * 
 */
public class RePairGrammar {

  /** Common prefix. */
  private static final char THE_R = 'R';

  /** The spacer. */
  private static final char SPACE = ' ';

  protected AtomicInteger numRules;

  protected Hashtable<Integer, RePairRule> theRules;

  protected String r0String;
  protected String r0ExpandedString;

  /** R0's interval, the whole series; null until {@link #buildIntervals} is called. */
  protected RuleInterval r0Interval;

  /**
   * Constructor.
   */
  public RePairGrammar() {
    super();
    // R0 is reserved
    this.numRules = new AtomicInteger(1);
    this.theRules = new Hashtable<Integer, RePairRule>();
  }

  public void setR0String(String str) {
    this.r0String = str;
  }

  public String getR0CompressedString() {
    return this.r0String;
  }

  public void setR0ExpnadedString(String str) {
    this.r0ExpandedString = str;
  }

  /**
   * Get all the rules as the map.
   * 
   * @return all the rules.
   */
  public Hashtable<Integer, RePairRule> getRules() {
    return theRules;
  }

  /**
   * Global method: iterates over all rules expanding them.
   */
  public void expandRules() {

    // iterate over all SAX containers
    for (int currentPositionIndex = 1; currentPositionIndex <= this.theRules
        .size(); currentPositionIndex++) {

      RePairRule rr = this.theRules.get(currentPositionIndex);
      String resultString = rr.toRuleString();

      int currentSearchStart = resultString.indexOf(THE_R);
      while (currentSearchStart >= 0) {

        int spaceIdx = resultString.indexOf(SPACE, currentSearchStart);

        String ruleName = resultString.substring(currentSearchStart, spaceIdx + 1);
        Integer ruleId = Integer.valueOf(ruleName.substring(1, ruleName.length() - 1));

        RePairRule rule = this.theRules.get(ruleId);
        if (rule != null) {
          if (rule.expandedRuleString.charAt(rule.expandedRuleString.length() - 1) == ' ') {
            resultString = resultString.replaceAll(ruleName, rule.expandedRuleString);
          }
          else {
            resultString = resultString.replaceAll(ruleName, rule.expandedRuleString + SPACE);
          }
        }

        currentSearchStart = resultString.indexOf("R", spaceIdx);
      }

      rr.setExpandedRule(resultString.trim());

    }

    // and the r0, String is immutable in Java
    //
    String resultString = this.r0String;

    int currentSearchStart = resultString.indexOf(THE_R);
    while (currentSearchStart >= 0) {
      int spaceIdx = resultString.indexOf(SPACE, currentSearchStart);
      String ruleName = resultString.substring(currentSearchStart, spaceIdx + 1);
      Integer ruleId = Integer.valueOf(ruleName.substring(1, ruleName.length() - 1));
      RePairRule rule = this.theRules.get(ruleId);
      if (rule != null) {
        if (rule.expandedRuleString.charAt(rule.expandedRuleString.length() - 1) == ' ') {
          resultString = resultString.replaceAll(ruleName, rule.expandedRuleString);
        }
        else {
          resultString = resultString.replaceAll(ruleName, rule.expandedRuleString + SPACE);
        }
      }
      currentSearchStart = resultString.indexOf("R", spaceIdx);
    }
    this.r0ExpandedString = resultString;

  }

  /**
   * Prints out the grammar as text.
   * 
   * @return textual representation of the grammar.
   */
  public String toGrammarRules() {
    StringBuffer sb = new StringBuffer();
    sb.append("R0 -> ").append(this.r0String).append("\n");
    for (int i = 1; i <= this.theRules.size(); i++) {
      RePairRule r = this.theRules.get(i);
      sb.append(THE_R).append(r.ruleNumber).append(" -> ").append(r.toRuleString()).append(" : ")
          .append(r.expandedRuleString).append(", ").append(r.occurrences).append("\n");
    }
    return sb.toString();
  }

  /**
   * Build a grammarviz-"portable" grammar object. R0 occurs once, at 0. After
   * {@link #buildIntervals} R0 has one interval, the whole series [0, n), and length n. Without a
   * series (buildIntervals not called) R0 has no interval and keeps the old sentinel: mean length
   * -1 and min-max length "-1 - -1". Sequitur's sentinel differs (see
   * {@link net.seninp.gi.sequitur.SAXRule#toGrammarRulesData()}).
   * 
   * @return a grammarviz-"portable" grammar object.
   */
  public GrammarRules toGrammarRulesData() {

    GrammarRules res = new GrammarRules();

    GrammarRuleRecord r0 = new GrammarRuleRecord();
    r0.setRuleNumber(0);
    r0.setRuleString(this.r0String);
    r0.setExpandedRuleString(this.r0ExpandedString);
    r0.setOccurrences(new int[] { 0 });
    if (null == r0Interval) {
      r0.setMeanLength(-1);
      r0.setMinMaxLength(new int[] { -1 });
    }
    else {
      // as in Sequitur: R0 covers the whole series once
      ArrayList<RuleInterval> r0Intervals = new ArrayList<RuleInterval>();
      r0Intervals.add(new RuleInterval(r0Interval.getStart(), r0Interval.getEnd()));
      r0.setRuleIntervals(r0Intervals);
      r0.setMeanLength(r0Interval.getLength());
      r0.setMinMaxLength(new int[] { r0Interval.getLength() });
    }
    res.addRule(r0);

    for (RePairRule rule : theRules.values()) {
      GrammarRuleRecord rec = new GrammarRuleRecord();

      rec.setRuleNumber(rule.ruleNumber);
      rec.setRuleString(rule.toRuleString());
      rec.setExpandedRuleString(rule.expandedRuleString);
      rec.setRuleYield(GIUtils.countWords(rule.expandedRuleString));
      rec.setOccurrences(rule.getOccurrences());
      rec.setRuleIntervals(rule.getRuleIntervals());
      rec.setRuleLevel(rule.getLevel());
      rec.setMinMaxLength(rule.getLengths());
      rec.setMeanLength(mean(rule.getRuleIntervals()));

      res.addRule(rec);
    }

    // count the rule use
    for (GrammarRuleRecord r : res) {
      String str = r.getRuleString();
      String[] tokens = str.split("\\s+");
      for (String t : tokens) {
        if (t.startsWith("R")) {
          Integer ruleId = Integer.valueOf(t.substring(1));
          GrammarRuleRecord rr = res.get(ruleId);
          int newFreq = rr.getRuleUseFrequency() + 1;
          rr.setRuleUseFrequency(newFreq);
        }
      }
    }

    return res;
  }

  /**
   * Builds a table of intervals corresponding to the grammar rules, as Sequitur does: each
   * occurrence covers every window its words stand for (see
   * {@link GIUtils#toTimeSeriesInterval}). R0 gets one interval, the whole series, in
   * {@link #toGrammarRulesData()}.
   * 
   * @param records the records to build intervals for.
   * @param originalTimeSeries the timeseries.
   * @param slidingWindowSize the sliding window size.
   */
  public void buildIntervals(SAXRecords records, double[] originalTimeSeries,
      int slidingWindowSize) {

    records.buildIndex();
    ArrayList<Integer> wordStarts = records.getAllIndices();
    this.r0Interval = new RuleInterval(0, originalTimeSeries.length);

    for (int ruleIdx = 1; ruleIdx <= this.theRules.size(); ruleIdx++) {

      RePairRule rr = this.theRules.get(ruleIdx);

      int wordCount = GIUtils.countWords(rr.expandedRuleString);
      for (int strPos : rr.getOccurrences()) {
        rr.ruleIntervals.add(GIUtils.toTimeSeriesInterval(wordStarts, strPos, wordCount,
            slidingWindowSize, originalTimeSeries.length));
      }
    }

  }

  private static int mean(ArrayList<RuleInterval> arrayList) {
    if (null == arrayList || arrayList.isEmpty()) {
      return 0;
    }
    int res = 0;
    int count = 0;
    for (RuleInterval ri : arrayList) {
      res = res + (ri.getEnd() - ri.getStart());
      count++;
    }
    return res / count;
  }

}
