package com.uepb.homescript;

public sealed interface Symbol {

    record Variable(Type type) implements Symbol {
    }

    record Device(DeviceKind kind) implements Symbol {
    }
}
