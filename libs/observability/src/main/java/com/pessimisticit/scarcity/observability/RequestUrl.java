package com.pessimisticit.scarcity.observability;

import java.net.URI;

/** The URL of an outgoing request, as semconv reports it. */
record RequestUrl(URI uri) {

    /** {@code url.full}: without user info, query or fragment. */
    String withoutQuery() {
        StringBuilder urlBuilder = new StringBuilder();
        if (uri.getScheme() != null) {
            urlBuilder.append(uri.getScheme()).append("://");
        }
        if (uri.getHost() != null) {
            urlBuilder.append(uri.getHost());
        }
        if (uri.getPort() != -1) {
            urlBuilder.append(':').append(uri.getPort());
        }
        if (uri.getRawPath() != null) {
            urlBuilder.append(uri.getRawPath());
        }
        return urlBuilder.toString();
    }

    /** The URI's port, or the scheme default (80/443); -1 if neither is known. */
    int port() {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        if ("http".equalsIgnoreCase(uri.getScheme())) {
            return 80;
        }
        if ("https".equalsIgnoreCase(uri.getScheme())) {
            return 443;
        }
        return -1;
    }
}
