package com.ctms.domain.report.entity;

public enum VisitType {
    ON_SITE("On-Site"),
    REMOTE("Remote");

    private final String label;

    VisitType(String label) { this.label = label; }

    public String getLabel() { return label; }
}
