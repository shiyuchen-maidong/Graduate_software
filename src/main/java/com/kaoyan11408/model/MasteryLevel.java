package com.kaoyan11408.model;

/** 错题的掌握等级，也是完成一次复习时可选的结果。 */
public enum MasteryLevel {
    STILL_WRONG("仍不会"),
    BARELY("勉强掌握"),
    SKILLED("熟练");

    private final String label;

    MasteryLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static MasteryLevel fromLabel(String label) {
        for (MasteryLevel level : values()) {
            if (level.label.equals(label)) {
                return level;
            }
        }
        throw new IllegalArgumentException("未知的掌握等级：" + label);
    }

    @Override
    public String toString() {
        return label;
    }
}
