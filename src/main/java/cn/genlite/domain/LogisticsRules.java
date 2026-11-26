package cn.genlite.domain;

/** Immutable logistics policy; tests for legacy saves may omit the rollout policy. */
public record LogisticsRules(int fuelCapacity,int supplyLevel,int energyPerItem) {}
