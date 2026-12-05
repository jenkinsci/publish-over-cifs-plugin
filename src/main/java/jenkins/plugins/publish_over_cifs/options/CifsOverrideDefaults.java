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

package jenkins.plugins.publish_over_cifs.options;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import jenkins.plugins.publish_over.options.InstanceConfigOptions;
import jenkins.plugins.publish_over.options.ParamPublishOptions;
import jenkins.plugins.publish_over.options.PublisherLabelOptions;
import jenkins.plugins.publish_over.options.PublisherOptions;
import jenkins.plugins.publish_over.options.RetryOptions;
import jenkins.plugins.publish_over.options.TransferOptions;
import jenkins.plugins.publish_over.view_defaults.manage_jenkins.Messages;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.accmod.restrictions.suppressions.SuppressRestrictedWarnings;

public class CifsOverrideDefaults extends CifsDefaults {

    private static final CifsPluginDefaults PLUGIN_DEFAULTS = new CifsPluginDefaults();

    private final CifsOverrideInstanceConfigDefaults overrideInstanceConfig;
    private final CifsOverrideParamPublishDefaults overrideParamPublish;
    private final CifsOverridePublisherDefaults overridePublisher;
    private final CifsOverridePublisherLabelDefaults overridePublisherLabel;
    private final CifsOverrideRetryDefaults overrideRetry;
    private final CifsOverrideTransferDefaults overrideTransfer;

    @DataBoundConstructor
    public CifsOverrideDefaults(final CifsOverrideInstanceConfigDefaults overrideInstanceConfig,
                                final CifsOverrideParamPublishDefaults overrideParamPublish,
                                final CifsOverridePublisherDefaults overridePublisher,
                                final CifsOverridePublisherLabelDefaults overridePublisherLabel,
                                final CifsOverrideRetryDefaults overrideRetry,
                                final CifsOverrideTransferDefaults overrideTransfer) {
        this.overrideInstanceConfig = overrideInstanceConfig;
        this.overrideParamPublish = overrideParamPublish;
        this.overridePublisher = overridePublisher;
        this.overridePublisherLabel = overridePublisherLabel;
        this.overrideRetry = overrideRetry;
        this.overrideTransfer = overrideTransfer;
    }

    // prevent the property type being clobbered in the descriptor map by using different names from the IF
    public CifsOverrideInstanceConfigDefaults getOverrideInstanceConfig() {
        return overrideInstanceConfig;
    }

    public CifsOverrideParamPublishDefaults getOverrideParamPublish() {
        return overrideParamPublish;
    }

    public CifsOverridePublisherDefaults getOverridePublisher() {
        return overridePublisher;
    }

    public CifsOverridePublisherLabelDefaults getOverridePublisherLabel() {
        return overridePublisherLabel;
    }

    public CifsOverrideRetryDefaults getOverrideRetry() {
        return overrideRetry;
    }

    public CifsOverrideTransferDefaults getOverrideTransfer() {
        return overrideTransfer;
    }

    // The job configuration forms read the getters below. The global configuration form always submits all six
    // groups, but Configuration as Code and other callers may leave some out. Such a group serves the plugin defaults.
    public InstanceConfigOptions getInstanceConfig() {
        return overrideInstanceConfig == null ? PLUGIN_DEFAULTS.getInstanceConfig() : overrideInstanceConfig;
    }

    public ParamPublishOptions getParamPublish() {
        return overrideParamPublish == null ? PLUGIN_DEFAULTS.getParamPublish() : overrideParamPublish;
    }

    public PublisherOptions getPublisher() {
        return overridePublisher == null ? PLUGIN_DEFAULTS.getPublisher() : overridePublisher;
    }

    public PublisherLabelOptions getPublisherLabel() {
        return overridePublisherLabel == null ? PLUGIN_DEFAULTS.getPublisherLabel() : overridePublisherLabel;
    }

    public RetryOptions getRetry() {
        return overrideRetry == null ? PLUGIN_DEFAULTS.getRetry() : overrideRetry;
    }

    public TransferOptions getTransfer() {
        return overrideTransfer == null ? PLUGIN_DEFAULTS.getTransfer() : overrideTransfer;
    }

    @Extension
    @Symbol("overrideDefaults")
    @SuppressRestrictedWarnings(jenkins.plugins.publish_over.view_defaults.manage_jenkins.Messages.class)
    public static class CifsOverrideDefaultsDescriptor extends CifsDefaultsDescriptor {

        @NonNull
        @Override
        public String getDisplayName() {
            return Messages.defaults_overrideDefaults();
        }

        public CifsPluginDefaults getPluginDefaults() {
            return PLUGIN_DEFAULTS;
        }

    }

}
