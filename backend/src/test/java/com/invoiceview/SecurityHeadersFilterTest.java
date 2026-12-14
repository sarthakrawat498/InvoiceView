package com.invoiceview;

import com.invoiceview.config.SecurityHeadersFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityHeadersFilterTest {

    @Test
    void preventsCachingAndAddsBrowserProtectionsToApiResponses() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/invoices/example");
        var response = new MockHttpServletResponse();

        new SecurityHeadersFilter().doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(response.getHeader("X-Frame-Options")).isEqualTo("DENY");
        assertThat(response.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
    }

    @Test
    void appliesAFrontendPolicyThatAllowsPrivateDocumentPreviews() throws Exception {
        var request = new MockHttpServletRequest("GET", "/");
        var response = new MockHttpServletResponse();

        new SecurityHeadersFilter().doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader("Cache-Control")).isNull();
        assertThat(response.getHeader("Content-Security-Policy"))
                .contains("default-src 'self'", "fonts.googleapis.com", "fonts.gstatic.com",
                        "object-src https:", "frame-src https:");
    }
}
