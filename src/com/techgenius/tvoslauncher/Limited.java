/*
 * Part of OneMore Launcher. Copyright 2026 @yxeguy.
 * Licensed under the Apache License, Version 2.0 (see LICENSE and NOTICE).
 */
package com.techgenius.tvoslauncher;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Stops reading after a set number of bytes, so that a faulty or hostile server cannot fill the memory or storage. */
final class Limited extends FilterInputStream {
    static final long TEXT = 8L << 20, FILE = 32L << 20;
    private long left;

    Limited(InputStream in, long most) {
        super(in);
        left = most;
    }

    private int count(int n) throws IOException {
        if (n > 0 && (left -= n) < 0) throw new IOException("Too much data");
        return n;
    }

    @Override public int read() throws IOException {
        int b = super.read();
        if (b >= 0) count(1);
        return b;
    }

    @Override public int read(byte[] b, int off, int len) throws IOException {
        return count(super.read(b, off, len));
    }

    @Override public boolean markSupported() {
        return false; // going back would count the same bytes twice
    }
}
