package com.greenhouse.model;

/**
 * Interface demonstrating Abstraction & Polymorphism across unrelated entities
 * (Plant watering schedules and Maintenance tasks) that share scheduling behavior.
 */
public interface Schedulable {
    String getNextActionDate();

    boolean isDueOrOverdue();

    String getSchedulePriority();
}
