# Lightweight target economy scoring

## Goal
Keep target recommendations fast. Do not run expensive analysis on every captured frame.

## Inputs that may be read visually
- visible reward value for a fish/target, when legible;
- current displayed shot cost / power setting, when legible;
- observed shots directed at a tracked target;
- observed reward/coin change after a target disappears, when the UI clearly attributes it.

If any input is unreadable or attribution is uncertain, mark it unknown. Do not invent a value.

## Fast path (per tracked target)
1. Read/cache reward and shot-cost UI values; refresh only when the UI region changes.
2. Track target position using the latest detections.
3. Count only clearly observed player shots associated with that target; otherwise label the count uncertain.
4. Calculate observed spend = observed associated shots × visible shot cost.
5. Calculate a simple break-even shot budget = visible reward / visible shot cost, when both are known.
6. Display observed spend and break-even budget, not a guaranteed profit or hit probability.

## Recommendation labels
- VALUE_UNKNOWN: reward or shot cost cannot be read.
- COST_RISING: observed spend is approaching the break-even budget.
- REWARD_ABOVE_OBSERVED_SPEND: visible reward exceeds observed spend; this is not proof the target will be caught.
- INSUFFICIENT_EVIDENCE: target attribution, shot count, or reward attribution is uncertain.

## Background analysis
More expensive comparisons can run at a lower frequency and only for a small shortlist of tracked targets. Cache unchanged UI values. Avoid rescanning the entire screen for every frame.

## Important limits
- The break-even budget is a simple arithmetic reference, not an expected-value model.
- Do not estimate capture probability until there is a sufficiently large, labelled dataset with measured outcomes.
- Do not infer hidden fish health, server state, payout rules, or guaranteed rewards.
- Use demo play only; recommendations should not trigger firing automatically.
