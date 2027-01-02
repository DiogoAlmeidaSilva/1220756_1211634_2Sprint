package pt.psoft.g1.psoftg1.shared.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ConcurrencyService {
    public static final String IF_MATCH = "If-Match";

    /**
     * The ETag of lms-reader-query is the version of the reader, followed by the version of the membership if it ever
     * changed ("3.2"). Only the first is compared, because a change of the reader does not replace the membership.
     */
    public Long getVersionFromIfMatchHeader(final String ifMatchHeader) {
        String version = ifMatchHeader;
        if (version.startsWith("\"")) {
            version = version.substring(1, version.length() - 1);
        }
        final int separator = version.indexOf('.');
        return Long.parseLong(separator < 0 ? version : version.substring(0, separator));
    }
}
