package com.research.experimentplatform.dto;

public record FactorialEffectsDTO(String measurementKey, Integer questionOrder, String questionText,
                                  String factorAName, String factorBName,
                                  Double factorAMainEffect, Double factorBMainEffect,
                                  Double interactionEffect) {}
