package dev.negotex.ops.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Collector for validator findings, in the order they were reported. */
public final class Diagnostics {

    private final List<Diagnostic> items = new ArrayList<>();

    public Diagnostics error(String code, String subject, String message) {
        items.add(new Diagnostic(Severity.ERROR, code, subject, message));
        return this;
    }

    public Diagnostics warning(String code, String subject, String message) {
        items.add(new Diagnostic(Severity.WARNING, code, subject, message));
        return this;
    }

    public Diagnostics addAll(Diagnostics other) {
        items.addAll(other.items);
        return this;
    }

    public boolean hasErrors() {
        return items.stream().anyMatch(d -> d.severity() == Severity.ERROR);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public List<Diagnostic> all() {
        return Collections.unmodifiableList(items);
    }

    public List<Diagnostic> errors() {
        return items.stream().filter(d -> d.severity() == Severity.ERROR).toList();
    }

    @Override
    public String toString() {
        return items.toString();
    }
}
