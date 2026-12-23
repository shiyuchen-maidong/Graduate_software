package com.kaoyan11408.model;

import java.time.LocalDate;

public record ReviewSchedule(int newStep, int intervalDays, LocalDate nextReviewAt) {
}
