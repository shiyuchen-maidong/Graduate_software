package com.kaoyan11408.model;

import java.util.List;

public record InkStroke(String color, double width, List<InkPoint> points) {
}
