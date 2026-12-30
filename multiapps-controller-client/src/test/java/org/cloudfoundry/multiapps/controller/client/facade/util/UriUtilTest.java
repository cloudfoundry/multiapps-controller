package org.cloudfoundry.multiapps.controller.client.facade.util;

import java.net.URI;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UriUtilTest {

    private static Stream<Arguments> encodeCharsTestCases() {
        Map<String, String> nullableHref = new HashMap<>();
        nullableHref.put("href", null);
        return Stream.of(
            Arguments.of("space,name", List.of(","), "space%2Cname"),
            Arguments.of("org space,name", List.of(",", " "), "org%20space%2Cname"),
            Arguments.of("plain-value", List.of(","), "plain-value"),
            Arguments.of("space,name", List.of(), "space,name"),
            Arguments.of("a,b,c", List.of(","), "a%2Cb%2Cc"),
            Arguments.of("a, b", List.of(",", " "), "a%2C%20b")
        );
    }

    @ParameterizedTest
    @MethodSource("encodeCharsTestCases")
    void testEncodeChars(String input, List<String> charsToEncode, String expected) {
        assertEquals(expected, UriUtil.encodeChars(input, charsToEncode));
    }

    private static Stream<Arguments> extractBaseUrlTestCases() {
        return java.util.stream.Stream.of(
            Arguments.of("https://api.example.com:8443/v3/apps", "https://api.example.com:8443"),
            Arguments.of("https://api.example.com/v3/apps?per_page=50", "https://api.example.com"),
            Arguments.of("http://localhost:9000/some/deep/path?x=1#frag", "http://localhost:9000"),
            Arguments.of("http://cf.example.org/", "http://cf.example.org")
        );
    }

    @ParameterizedTest
    @MethodSource("extractBaseUrlTestCases")
    void testExtractBaseUrl(String inputUrl, String expectedBaseUrl) throws Exception {
        String result = UriUtil.extractBaseUrl(new URI(inputUrl).toURL())
                               .toString();
        assertEquals(expectedBaseUrl, result);
    }

    private static Stream<Arguments> resolveV3ApiUrlTestCases() throws Exception {
        Map<String, Object> nullableHref = new HashMap<>();
        nullableHref.put("href", null);
        return Stream.of(
            Arguments.of(Map.of("cloud_controller_v3", Map.of("href", "https://api.example.com/v3")), "https://api.example.com/v3"),
            Arguments.of(Map.of(), "https://api.example.com/v3"),
            Arguments.of(Map.of("cloud_controller_v3", Map.of()), "https://api.example.com/v3"),
            Arguments.of(Map.of("cloud_controller_v3", nullableHref), "https://api.example.com/v3"),
            Arguments.of(null, "https://api.example.com/v3")
        );
    }

    @ParameterizedTest
    @MethodSource("resolveV3ApiUrlTestCases")
    void testResolveV3ApiUrl(Map<String, Object> links, String expectedUrl) throws Exception {
        String result = UriUtil.resolveV3ApiUrl(controllerUrl(), links)
                               .toString();
        assertEquals(expectedUrl, result);
    }

    private static Stream<Arguments> resolveLogCacheUrlTestCases() throws Exception {
        return Stream.of(
            Arguments.of("https://api.example.com", Map.of("log_cache", Map.of("href", "https://log-cache.example.com")),
                         "https://log-cache.example.com"),
            Arguments.of("https://api.example.com", Map.of(), "https://log-cache.example.com"),
            Arguments.of("https://cf.example.com", Map.of(), "https://log-cache.cf.example.com"),
            Arguments.of("https://api.example.com", Map.of("log_cache", Map.of()), "https://log-cache.example.com"),
            Arguments.of("https://api.example.com", null, "https://log-cache.example.com")
        );
    }

    @ParameterizedTest
    @MethodSource("resolveLogCacheUrlTestCases")
    void testResolveLogCacheUrl(String controllerUrlString, Map<String, Object> links, String expectedUrl) throws Exception {
        URL controllerUrl = new URI(controllerUrlString).toURL();
        String result = UriUtil.resolveLogCacheUrl(controllerUrl, links)
                               .toString();
        assertEquals(expectedUrl, result);
    }

    private static URL controllerUrl() throws Exception {
        return new URI("https://api.example.com").toURL();
    }

}
