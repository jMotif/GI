package net.seninp.gi.rulepruner;

import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Implement algorithm for pruning rules based on optimal covering search.
 *
 * <p>
 * Objective: the same coverage as the greedy cover (step 1), with as few rules as greedy
 * selection followed by the swap step (step 2) finds. It is a heuristic, not a minimum cover.
 *
 * <ol>
 * <li>Greedy cover: repeatedly take the rule with the best cover delta (newly covered points
 * weighted by encoding size) while some rule covers a point not yet covered; after each step drop
 * chosen rules the others cover completely, checking them in ascending rule number.</li>
 * <li>Swap step: take the unchosen rules in ascending rule number. If adding one lets two or more
 * chosen rules go without losing coverage, add it and drop them; repeat until no swap applies.
 * Chosen rules are dropped in ascending order of the points they cover (the sum of their interval
 * lengths), ties by rule number, re-checking coverage after each drop.</li>
 * </ol>
 * Every order is explicit (the chosen rules are kept in a TreeSet), so the result does not depend
 * on hash iteration order.
 */
public class RulePruningAlgorithm {

  private static Logger logger = LoggerFactory.getLogger(RulePruningAlgorithm.class);

  private GrammarRules grammarRules;
  private boolean[] range;
  private Set<Integer> usedRules;
  private Set<Integer> removedRules;

  public RulePruningAlgorithm(GrammarRules grammarRules, int tsLength) {
    this.grammarRules = grammarRules;
    this.range = new boolean[tsLength];

    // these are the rules used in the current cover, iterated in ascending rule number
    this.usedRules = new TreeSet<>();
    usedRules.add(0);

    // these are the rules that were excluded as not contributing anymore
    this.removedRules = new HashSet<>();
  }

  public void pruneRules() {
    // do until all ranges are covered BUT break if no more coverage left
    while (RulePrunerFactory.hasEmptyRanges(range)) {

      GrammarRuleRecord bestRule = this.findRuleWithOptimalCover();
      if (bestRule == null) {
        // i.e. no delta found; no more coverage left
        break;
      }

      usedRules.add(bestRule.getRuleNumber());
      this.removeOverlappingRules();

      // add the new candidate and keep the track of cover
      range = RulePrunerFactory.updateRanges(range, bestRule.getRuleIntervals());
    }

    this.swapRules();

    if (logger.isDebugEnabled()) {
      String rulesAsStrings = Arrays.toString(usedRules.toArray(new Integer[usedRules.size()]));
      logger.debug("Best cover {}", rulesAsStrings);
    }
  }

  /**
   * @return rule with optimal cover, or null if no rule covers a point not yet covered.
   */
  private GrammarRuleRecord findRuleWithOptimalCover() {
    GrammarRuleRecord bestRule = null;
    // only a rule that covers a new point counts (GI-6); zero-gain rules are for swapRules()
    double bestDelta = 0.0;

    for (GrammarRuleRecord rule : grammarRules) {
      int id = rule.getRuleNumber();
      if (!usedRules.contains(id) && !removedRules.contains(id)) {
        double delta = this.getCoverDelta(rule);
        if (delta > bestDelta) {
          bestDelta = delta;
          bestRule = rule;
        }
      }
    }
    return bestRule;
  }

  /**
   * Computes the delta value for the suggested rule candidate.
   *
   * @param rule the grammatical rule candidate.
   * @return the delta value.
   */
  public double getCoverDelta(GrammarRuleRecord rule) {

    // counts which uncovered points shall be covered
    int new_cover = 0;

    // counts overlaps with previously covered ranges
    int overlapping_cover = 0;

    // perform the sum computation
    for (RuleInterval i : rule.getRuleIntervals()) {
      int start = i.getStart();
      int end = i.getEnd();
      for (int j = start; j < end; j++) {
        if (range[j]) {
          overlapping_cover++;
        }
        else {
          new_cover++;
        }
      }
    }

    // if covers nothing, return 0
    if (0 == new_cover) {
      return 0.0;
    }

    // if zero overlap, return full weighted cover
    if (0 == overlapping_cover) {
      return (double) new_cover
              / (double) (rule.getExpandedRuleString().length() + rule.getRuleIntervals().size());
    }

    // else divide newly covered points amount by the sum of the rule string length and occurrence
    // (i.e. encoding size)
    return ((double) new_cover / (double) (new_cover + overlapping_cover))
            / (double) (rule.getExpandedRuleString().length() + rule.getRuleIntervals().size());
  }

  private void removeOverlappingRules() {
    List<RuleInterval> currentCovering = this.usedRuleCovering();
    int[] coveringCounts = this.intervalCoveringCounts(currentCovering);
    int intervalCount = 0;

    boolean continueSearch = true;
    while (continueSearch) {
      continueSearch = false;

      for (int currentRuleId : usedRules) { // used rules are those in the current cover
        if (0 == currentRuleId) {
          continue;
        }

        // the set of intervals in consideration
        GrammarRuleRecord currentRule = grammarRules.get(currentRuleId);
        List<RuleInterval> currentRuleIntervals = currentRule.getRuleIntervals();

        intervalCount -= currentRuleIntervals.size();
        if (intervalCount == 0) {
          break; // this only happens with a single rule, when nothing to compare with
        }
        this.removeFromCoveringCounts(coveringCounts, currentRuleIntervals);

        if (this.isCompletelyCoveredBy(coveringCounts, currentRuleIntervals)) {
          usedRules.remove(currentRuleId);
          removedRules.add(currentRuleId); // we would not consider it later on
          continueSearch = true;
          break;
        }
        else {
          // add the removed rules back into the covering to properly check next rule.
          intervalCount += currentRuleIntervals.size();
          this.updateCoveringCounts(coveringCounts, currentRuleIntervals);
          logger.trace("rule {} can't be removed", currentRule.getRuleName());
        }
      }
    }
  }

  /**
   * The swap step. Before 2.2.0 the greedy loop kept taking zero-gain rules while any point stayed
   * uncovered, and such a rule could make several chosen rules redundant, which were then dropped:
   * a swap by accident, in hash order, and only on series the rules do not cover completely. This
   * method makes the swap explicit and deterministic. A plain pass that drops redundant rules
   * would find nothing, because removeOverlappingRules() already drops them after every greedy
   * step.
   */
  private void swapRules() {
    int[] counts = this.intervalCoveringCounts(this.usedRuleCovering());

    List<Integer> candidates = new ArrayList<>();
    for (GrammarRuleRecord rule : grammarRules) {
      if (0 != rule.getRuleNumber()) {
        candidates.add(rule.getRuleNumber());
      }
    }
    Collections.sort(candidates);

    boolean swapped = true;
    while (swapped) {
      swapped = false;
      for (int candidateId : candidates) {
        if (usedRules.contains(candidateId)) {
          continue;
        }
        List<RuleInterval> candidate = grammarRules.get(candidateId).getRuleIntervals();
        // a rule that adds coverage cannot be left after the greedy loop; skip it to be safe
        if (candidate.isEmpty() || !this.isCompletelyCoveredBy(counts, candidate)) {
          continue;
        }
        this.updateCoveringCounts(counts, candidate);

        List<Integer> dropped = new ArrayList<>();
        for (int ruleId : this.overlappingUsedRules(candidate)) {
          List<RuleInterval> intervals = grammarRules.get(ruleId).getRuleIntervals();
          this.removeFromCoveringCounts(counts, intervals);
          if (this.isCompletelyCoveredBy(counts, intervals)) {
            dropped.add(ruleId);
          }
          else {
            this.updateCoveringCounts(counts, intervals);
          }
        }

        if (dropped.size() >= 2) {
          usedRules.add(candidateId);
          removedRules.remove(candidateId);
          usedRules.removeAll(dropped);
          removedRules.addAll(dropped);
          swapped = true;
          logger.trace("swapped rule {} in for {}", candidateId, dropped);
        }
        else {
          for (int ruleId : dropped) {
            this.updateCoveringCounts(counts, grammarRules.get(ruleId).getRuleIntervals());
          }
          this.removeFromCoveringCounts(counts, candidate);
        }
      }
    }
  }

  /**
   * The chosen rules (R0 excluded) with an interval that overlaps one of the given intervals, in
   * ascending order of the points they cover, ties by rule number.
   */
  private List<Integer> overlappingUsedRules(List<RuleInterval> intervals) {
    List<Integer> res = new ArrayList<>();
    for (int ruleId : usedRules) {
      if (0 != ruleId && overlaps(grammarRules.get(ruleId).getRuleIntervals(), intervals)) {
        res.add(ruleId);
      }
    }
    res.sort(Comparator.comparingInt((Integer id) -> pointCount(grammarRules.get(id)))
        .thenComparingInt(id -> id));
    return res;
  }

  private static boolean overlaps(List<RuleInterval> a, List<RuleInterval> b) {
    for (RuleInterval x : a) {
      for (RuleInterval y : b) {
        if (x.getStart() < y.getEnd() && y.getStart() < x.getEnd()) {
          return true;
        }
      }
    }
    return false;
  }

  private static int pointCount(GrammarRuleRecord rule) {
    int res = 0;
    for (RuleInterval i : rule.getRuleIntervals()) {
      res += i.getEnd() - i.getStart();
    }
    return res;
  }

  private List<RuleInterval> usedRuleCovering() {
    List<RuleInterval> covering = new ArrayList<>();
    for (int ridB : usedRules) { // used rules are those in the current cover
      if (0 == ridB) {
        continue;
      }
      covering.addAll(grammarRules.get(ridB).getRuleIntervals());
    }
    return covering;
  }

  private int[] intervalCoveringCounts(List<RuleInterval> intervals) {
    int[] coveringCount = new int[range.length];
    this.updateCoveringCounts(coveringCount, intervals);
    return coveringCount;
  }

  private void updateCoveringCounts(int[] covering, List<RuleInterval> intervals) {
    for (RuleInterval i : intervals) {
      for (int j = i.getStart(); j < i.getEnd(); j++) {
        covering[j] += 1;
      }
    }
  }

  private void removeFromCoveringCounts(int[] covering, List<RuleInterval> intervals) {
    for (RuleInterval i : intervals) {
      for (int j = i.getStart(); j < i.getEnd(); j++) {
        covering[j] -= 1;
      }
    }
  }

  /**
   * Checks if the cover is complete.
   *
   * @param isCovered the cover.
   * @param intervals set of rule intervals.
   * @return true if the set complete.
   */
  private boolean isCompletelyCoveredBy(int[] isCovered, List<RuleInterval> intervals) {
    for (RuleInterval i : intervals) {
      for (int j = i.getStart(); j < i.getEnd(); j++) {
          if (isCovered[j] == 0) {
            return false;
          }
      }
    }
    return true;
  }

  public GrammarRules regularizePrunedRules() {
    GrammarRules prunedRules = new GrammarRules();

    for (Integer rId : usedRules) {
      StringBuilder newRuleStr = this.buildExpandedRuleString(rId);
      if (newRuleStr.length() > 0) {
        newRuleStr.delete(newRuleStr.length() - 1, newRuleStr.length());
      }

      GrammarRuleRecord regRule = grammarRules.get(rId);
      regRule.setRuleString(newRuleStr.toString());
      prunedRules.addRule(regRule);
    }

    if (logger.isDebugEnabled()) {
      this.logRegularizationResults();
    }

    return prunedRules;
  }

  private StringBuilder buildExpandedRuleString(Integer rId) {
    String oldRuleStr = grammarRules.get(rId).getRuleString();
    String[] tokens = oldRuleStr.split("\\s+");
    StringBuilder newRuleStr = new StringBuilder();

    for (String t : tokens) {
      if (t.startsWith("R")) {
        Integer ruleId = Integer.valueOf(t.substring(1));
        if (usedRules.contains(ruleId)) {
          newRuleStr.append(t).append(" ");
        } else {
          logger.trace("updating the rule " + rId);
          newRuleStr.append(resolve(ruleId)).append(" ");
        }
      } else {
        newRuleStr.append(t).append(" ");
      }
    }

    return newRuleStr;
  }

  private String resolve(Integer ruleId) {
    StringBuilder newRuleStr = this.buildExpandedRuleString(ruleId);
    if (newRuleStr.length() > 0) {
      newRuleStr.delete(newRuleStr.length() - 1, newRuleStr.length());
    }
    return newRuleStr.toString();
  }

  private void logRegularizationResults() {
    // process the R0 for discrepancies
    //
    // split the rule string onto constituting tokens
    //
    String ruleStr = grammarRules.get(0).getRuleString();
    StringBuilder newRuleString = new StringBuilder();
    String[] tokens = ruleStr.split("\\s+");
    for (String t : tokens) {
      if (t.startsWith("R")) {
        Integer rId = Integer.valueOf(t.substring(1));
        if (usedRules.contains(rId)) {
          newRuleString.append(t).append(" ");
        } else {
          logger.debug("removed rule " + rId + " from R0");
        }
      }
    }

    if (newRuleString.length() > 0) {
      newRuleString.delete(newRuleString.length() - 1, newRuleString.length());
    }

    GrammarRuleRecord newR0 = new GrammarRuleRecord();
    newR0.setRuleNumber(0);
    newR0.setRuleString(newRuleString.toString());
    logger.trace(newR0.toString());
  }
}
