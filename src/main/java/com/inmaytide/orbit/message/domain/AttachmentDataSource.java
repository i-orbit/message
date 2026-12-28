package com.inmaytide.orbit.message.domain;

import jakarta.activation.DataSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.function.Supplier;

public record AttachmentDataSource(
        String name,
        String contentType,
        Supplier<InputStream> inputStreamSupplier
) implements DataSource {

    @Override
    public InputStream getInputStream() throws IOException {
        return inputStreamSupplier.get();
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        throw new IOException("Data source is read-only");
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public String getName() {
        return name;
    }

}
