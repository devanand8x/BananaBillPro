package com.bananabill.common.service;

/**
 * Counter Service Interface — Defines the contract for atomic sequence generation.
 *
 * <p>Provides methods for generating unique, sequential identifiers
 * such as bill numbers, backed by an atomic counter store.</p>
 */
public interface ICounterService {

    /**
     * Get the next value in a named sequence, atomically incrementing it.
     *
     * @param sequenceName the name of the sequence
     * @return the next sequence value
     */
    long getNextSequence(String sequenceName);

    /**
     * Generate a unique bill number based on the current year-month and an atomic sequence.
     *
     * @return a formatted bill number string (e.g. "BB2606000001")
     */
    String generateBillNumber();

    /**
     * Reset a named sequence to a specific start value.
     *
     * @param sequenceName the name of the sequence to reset
     * @param startValue   the value to reset the sequence to
     */
    void resetSequence(String sequenceName, long startValue);
}
