package com.kaoyan11408.service;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;

/** 应用级的数据变更通知，后续悬浮条也监听它。 */
public final class AppState {
    private final IntegerProperty revision = new SimpleIntegerProperty(0);

    public ReadOnlyIntegerProperty revisionProperty() {
        return revision;
    }

    public int revision() {
        return revision.get();
    }

    public void markDataChanged() {
        revision.set(revision.get() + 1);
    }
}
