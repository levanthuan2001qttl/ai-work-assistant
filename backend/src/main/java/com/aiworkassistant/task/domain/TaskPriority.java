package com.aiworkassistant.task.domain;

public enum TaskPriority {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    URGENT(4);

    /** Mức độ để sắp xếp (lưu dạng chữ trong DB nên không sắp xếp theo chuỗi được). */
    private final int weight;

    TaskPriority(int weight) {
        this.weight = weight;
    }

    public int weight() {
        return weight;
    }
}
