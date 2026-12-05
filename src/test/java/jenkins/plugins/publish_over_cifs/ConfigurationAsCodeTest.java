/*
 * The MIT License
 *
 * Copyright (C) 2010-2011 by Anthony Robinson
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package jenkins.plugins.publish_over_cifs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.util.Secret;
import io.jenkins.plugins.casc.ConfigurationAsCode;
import io.jenkins.plugins.casc.misc.ConfiguredWithCode;
import io.jenkins.plugins.casc.misc.JenkinsConfiguredWithCodeRule;
import io.jenkins.plugins.casc.misc.junit.jupiter.WithJenkinsConfiguredWithCode;
import jenkins.plugins.publish_over_cifs.options.CifsOverrideDefaults;
import jenkins.plugins.publish_over_cifs.options.CifsPluginDefaults;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.SimpleFormatter;
import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.htmlunit.util.NameValuePair;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.LogRecorder;

@WithJenkinsConfiguredWithCode
class ConfigurationAsCodeTest {

    private static final String PASSWORD = "cifs-secret";

    @Test
    @ConfiguredWithCode("configuration-as-code.yml")
    void shouldImportAllSystemConfiguration(JenkinsConfiguredWithCodeRule rule) {
        assertSystemConfiguration(rule);
    }

    @Test
    @ConfiguredWithCode("configuration-as-code.yml")
    void shouldExportAndReapplyAllSystemConfiguration(JenkinsConfiguredWithCodeRule rule) throws Exception {
        String exported = rule.exportToString(true);

        assertTrue(exported.contains("cifsPublisher:"));
        assertTrue(exported.contains("overrideDefaults:"));
        assertTrue(exported.contains("winsServer: \"192.0.2.10\""));
        assertFalse(exported.contains(PASSWORD));

        CifsPublisherPlugin.Descriptor descriptor = descriptor(rule);
        descriptor.setHostConfigurations(List.of());
        descriptor.setDefaults(new CifsPluginDefaults());
        rule.jenkins.getGlobalNodeProperties().clear();

        Path exportedFile = Files.createTempFile(rule.jenkins.getRootDir().toPath(), "cifs-casc-", ".yml");
        Files.writeString(exportedFile, exported);
        ConfigurationAsCode.get().configure(exportedFile.toString());

        assertSystemConfiguration(rule);
    }

    @Test
    @ConfiguredWithCode("configuration-as-code-minimal.yml")
    void shouldApplyDefaultsToOmittedHostAttributes(JenkinsConfiguredWithCodeRule rule) {
        CifsHostConfiguration host = descriptor(rule).getHostConfigurations().get(0);

        assertEquals("minimal", host.getName());
        assertEquals(CifsHostConfiguration.DEFAULT_PORT, host.getPort());
        assertEquals(CifsHostConfiguration.DEFAULT_BUFFER_SIZE, host.getBufferSize());
        assertEquals(CifsHostConfiguration.SmbVersions.SMB_V2, host.getSmbVersion());
        assertEquals(30000, host.getTimeout());
        assertEquals(PASSWORD, plainPassword(host));
    }

    @Test
    @ConfiguredWithCode("configuration-as-code-partial.yml")
    void shouldFallBackToPluginDefaultsForOmittedOptionGroups(JenkinsConfiguredWithCodeRule rule) throws Exception {
        CifsOverrideDefaults defaults = assertInstanceOf(CifsOverrideDefaults.class, descriptor(rule).getDefaults());

        assertEquals(4, defaults.getRetry().getRetries());
        assertEquals(CifsPluginDefaults.GLOBAL_DEFAULTS.getRetryDelay(), defaults.getRetry().getRetryDelay());

        assertEquals(
                CifsPluginDefaults.GLOBAL_DEFAULTS.getPatternSeparator(),
                defaults.getTransfer().getPatternSeparator());
        assertNotNull(defaults.getInstanceConfig());
        assertNotNull(defaults.getParamPublish());
        assertNotNull(defaults.getPublisher());
        assertNotNull(defaults.getPublisherLabel());

        // the fallback is not written back: only the group that was set is stored and exported
        assertNull(defaults.getOverrideInstanceConfig());
        assertNull(defaults.getOverrideParamPublish());
        assertNull(defaults.getOverridePublisher());
        assertNull(defaults.getOverridePublisherLabel());
        assertNull(defaults.getOverrideTransfer());
        String exported = rule.exportToString(true);
        assertTrue(exported.contains("overrideRetry:"));
        assertFalse(exported.contains("overrideTransfer:"));
    }

    @Test
    @ConfiguredWithCode("configuration-as-code-nameless-host.yml")
    void shouldLookUpHostsWhenAnotherHostHasNoName(JenkinsConfiguredWithCodeRule rule) {
        CifsPublisherPlugin.Descriptor descriptor = descriptor(rule);

        assertEquals(2, descriptor.getHostConfigurations().size());
        assertNull(descriptor.getHostConfigurations().get(0).getName());
        assertEquals("files.example.test", descriptor.getConfiguration("primary").getHostname());
        assertNull(descriptor.getConfiguration("missing"));
        assertNull(descriptor.getConfiguration(null));
    }

    @Test
    void shouldNotLogPlainTextPasswordOnImport(JenkinsConfiguredWithCodeRule rule) throws Exception {
        Path fixture = Path.of(getClass().getResource("configuration-as-code.yml").toURI());

        try (LogRecorder logging = new LogRecorder().record("io.jenkins.plugins.casc", Level.FINE).capture(10000)) {
            ConfigurationAsCode.get().configure(fixture.toString());

            SimpleFormatter formatter = new SimpleFormatter();
            List<String> messages =
                    logging.getRecords().stream().map(formatter::formatMessage).toList();
            assertTrue(
                    messages.stream().anyMatch(m -> m.contains("CifsHostConfiguration.password = ****")),
                    "the password assignment should be logged masked");
            assertTrue(
                    messages.stream().noneMatch(m -> m.contains(PASSWORD)),
                    "the plain text password must not be logged");
        }

        assertEquals(PASSWORD, plainPassword(descriptor(rule).getHostConfigurations().get(0)));
    }

    @Test
    @ConfiguredWithCode("configuration-as-code.yml")
    void shouldKeepHostConfigurationWhenGlobalFormIsSaved(JenkinsConfiguredWithCodeRule rule) throws Exception {
        rule.configRoundtrip();

        assertHostConfiguration(descriptor(rule));
    }

    @Test
    void shouldBindPasswordWhenTestingConnection(JenkinsConfiguredWithCodeRule rule) throws Exception {
        URL url = new URL(
                rule.getURL(), "descriptorByName/" + CifsPublisherPlugin.class.getName() + "/testConnection");
        WebRequest request = new WebRequest(url, HttpMethod.POST);
        // the empty hostname makes the check stop before it opens a connection
        request.setRequestParameters(List.of(
                new NameValuePair("name", "primary"),
                new NameValuePair("hostname", ""),
                new NameValuePair("username", "EXAMPLE\\jenkins"),
                new NameValuePair("password", PASSWORD),
                new NameValuePair("remoteRootDir", "artifacts/releases"),
                new NameValuePair("port", "445"),
                new NameValuePair("timeout", "30000"),
                new NameValuePair("bufferSize", "4096"),
                new NameValuePair("smbVersion", "SMB_V3")));

        JenkinsRule.WebClient client = rule.createWebClient();
        String response =
                client.getPage(client.addCrumb(request)).getWebResponse().getContentAsString();

        assertTrue(response.contains("BapPublisherException"), response);
    }

    private static CifsPublisherPlugin.Descriptor descriptor(JenkinsConfiguredWithCodeRule rule) {
        return rule.jenkins.getDescriptorByType(CifsPublisherPlugin.Descriptor.class);
    }

    private static String plainPassword(CifsHostConfiguration host) {
        return Secret.toString(Secret.decrypt(host.getEncryptedPassword()));
    }

    private static void assertHostConfiguration(CifsPublisherPlugin.Descriptor descriptor) {
        assertEquals(1, descriptor.getHostConfigurations().size());
        CifsHostConfiguration host = descriptor.getHostConfigurations().get(0);
        assertEquals("primary", host.getName());
        assertEquals("files.example.test", host.getHostname());
        assertEquals("EXAMPLE\\jenkins", host.getUsername());
        assertEquals(PASSWORD, plainPassword(host));
        assertEquals("artifacts/releases", host.getRemoteRootDir());
        assertEquals(1445, host.getPort());
        assertEquals(45000, host.getTimeout());
        assertEquals(8192, host.getBufferSize());
        assertEquals(CifsHostConfiguration.SmbVersions.SMB_V3, host.getSmbVersion());
    }

    private static void assertSystemConfiguration(JenkinsConfiguredWithCodeRule rule) {
        CifsPublisherPlugin.Descriptor descriptor = descriptor(rule);

        assertHostConfiguration(descriptor);

        CifsOverrideDefaults defaults = assertInstanceOf(CifsOverrideDefaults.class, descriptor.getDefaults());
        assertTrue(defaults.getOverrideInstanceConfig().isAlwaysPublishFromMaster());
        assertTrue(defaults.getOverrideInstanceConfig().isContinueOnError());
        assertTrue(defaults.getOverrideInstanceConfig().isFailOnError());
        assertTrue(defaults.getOverrideInstanceConfig().isPublishWhenFailed());
        assertEquals("CIFS_PUBLISH", defaults.getOverrideParamPublish().getParameterName());
        assertEquals("primary", defaults.getOverridePublisher().getConfigName());
        assertTrue(defaults.getOverridePublisher().isUseWorkspaceInPromotion());
        assertTrue(defaults.getOverridePublisher().isUsePromotionTimestamp());
        assertTrue(defaults.getOverridePublisher().isVerbose());
        assertEquals("release", defaults.getOverridePublisherLabel().getLabel());
        assertEquals(4, defaults.getOverrideRetry().getRetries());
        assertEquals(15000, defaults.getOverrideRetry().getRetryDelay());
        assertEquals("target/*.zip", defaults.getOverrideTransfer().getSourceFiles());
        assertEquals("target/*-sources.zip", defaults.getOverrideTransfer().getExcludes());
        assertEquals("target", defaults.getOverrideTransfer().getRemovePrefix());
        assertEquals("builds/${BUILD_NUMBER}", defaults.getOverrideTransfer().getRemoteDirectory());
        assertTrue(defaults.getOverrideTransfer().isFlatten());
        assertTrue(defaults.getOverrideTransfer().isRemoteDirectorySDF());
        assertTrue(defaults.getOverrideTransfer().isCleanRemote());
        assertTrue(defaults.getOverrideTransfer().isNoDefaultExcludes());
        assertTrue(defaults.getOverrideTransfer().isMakeEmptyDirs());
        assertEquals("[, ]+", defaults.getOverrideTransfer().getPatternSeparator());

        CifsNodeProperties nodeProperties = rule.jenkins.getGlobalNodeProperties().get(CifsNodeProperties.class);
        assertEquals("192.0.2.10", nodeProperties.getWinsServer());
    }
}
