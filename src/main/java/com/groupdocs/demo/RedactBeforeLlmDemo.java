package com.groupdocs.demo;

// Topic: Redact sensitive text and metadata from a Word document before sending it to an LLM.
// Uses GroupDocs.Redaction for Java: exact phrase, regex PII patterns, and full metadata erase.

import com.groupdocs.redaction.Redaction;
import com.groupdocs.redaction.RedactionStatus;
import com.groupdocs.redaction.Redactor;
import com.groupdocs.redaction.RedactorChangeLog;
import com.groupdocs.redaction.licensing.License;
import com.groupdocs.redaction.options.RasterizationOptions;
import com.groupdocs.redaction.redactions.ExactPhraseRedaction;
import com.groupdocs.redaction.redactions.EraseMetadataRedaction;
import com.groupdocs.redaction.redactions.MetadataFilters;
import com.groupdocs.redaction.redactions.RegexRedaction;
import com.groupdocs.redaction.redactions.ReplacementOptions;

import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Paths;

public final class RedactBeforeLlmDemo {

    private static final String DOCS = "documents";
    private static final String RESULT = "Result";

    public static void main(String[] args) throws Exception {
        new File(DOCS).mkdirs();
        new File(RESULT).mkdirs();
        applyLicense();

        String sourceDocx = Paths.get(DOCS, "sample.docx").toString();
        if (!new File(sourceDocx).exists()) {
            System.err.println("Missing source document: " + new File(sourceDocx).getAbsolutePath());
            System.exit(1);
        }

        String phraseOut = Paths.get(RESULT, "llm-exact-phrase.docx").toString();
        String regexOut = Paths.get(RESULT, "llm-regex-pii.docx").toString();
        String pipelineOut = Paths.get(RESULT, "llm-ready.docx").toString();

        RedactionStatus phraseStatus = redactExactPhrase(sourceDocx, phraseOut, "John Doe", "[NAME]");
        System.out.println("Exact phrase status: " + phraseStatus);
        System.out.println("Exact phrase output: " + new File(phraseOut).getAbsolutePath());

        RedactionStatus regexStatus = redactPiiWithRegex(
                sourceDocx,
                regexOut,
                "\\d{2}\\s*\\d{2}[^\\d]*\\d{6}",
                Color.BLACK);
        System.out.println("Regex PII status: " + regexStatus);
        System.out.println("Regex PII output: " + new File(regexOut).getAbsolutePath());

        RedactionStatus pipelineStatus = redactBeforeLlmPipeline(sourceDocx, pipelineOut, "John Doe");
        System.out.println("LLM pipeline status: " + pipelineStatus);
        System.out.println("LLM-ready output: " + new File(pipelineOut).getAbsolutePath());

        boolean ok = phraseStatus != RedactionStatus.Failed
                && regexStatus != RedactionStatus.Failed
                && pipelineStatus != RedactionStatus.Failed
                && new File(phraseOut).isFile()
                && new File(regexOut).isFile()
                && new File(pipelineOut).isFile();
        System.exit(ok ? 0 : 2);
    }

    private static void applyLicense() {
        // Point this at your .lic file to remove evaluation limits.
        // Get a free temporary licence: https://purchase.groupdocs.com/temporary-license
        String licensePath = "REPLACE_WITH_YOUR_LICENSE_PATH";
        if (new File(licensePath).exists()) {
            new License().setLicense(licensePath);
            System.out.println("[license] applied");
        } else {
            System.out.println("[license] no licence set - running in evaluation mode");
        }
    }

    /**
     * Replaces every occurrence of a fixed personal name with an exemption token.
     * @remarks Opens the source with Redactor, applies ExactPhraseRedaction with a
     *          string ReplacementOptions value, and writes an editable DOCX via a stream
     *          save with rasterization disabled.
     */
    static RedactionStatus redactExactPhrase(
            String sourcePath,
            String outputPath,
            String phrase,
            String replacement) throws Exception {
        final Redactor redactor = new Redactor(sourcePath);
        try {
            RedactorChangeLog result = redactor.apply(
                    new ExactPhraseRedaction(phrase, new ReplacementOptions(replacement)));
            if (result.getStatus() != RedactionStatus.Failed) {
                saveAsOriginalFormat(redactor, outputPath);
            }
            return result.getStatus();
        } finally {
            redactor.close();
        }
    }

    /**
     * Covers text that matches a PII-style regular expression with a solid color box.
     * @remarks Applies RegexRedaction with a Color ReplacementOptions value so matched
     *          digit patterns (e.g. national ID-like sequences) are permanently masked
     *          before the document is handed to an LLM pipeline.
     */
    static RedactionStatus redactPiiWithRegex(
            String sourcePath,
            String outputPath,
            String pattern,
            Color boxColor) throws Exception {
        final Redactor redactor = new Redactor(sourcePath);
        try {
            RedactorChangeLog result = redactor.apply(
                    new RegexRedaction(pattern, new ReplacementOptions(boxColor)));
            if (result.getStatus() != RedactionStatus.Failed) {
                saveAsOriginalFormat(redactor, outputPath);
            }
            return result.getStatus();
        } finally {
            redactor.close();
        }
    }

    /**
     * Runs the full pre-LLM hygiene pass: name redaction, digit-pattern masking, and metadata erase.
     * @remarks Builds a Redaction array with ExactPhraseRedaction, RegexRedaction, and
     *          EraseMetadataRedaction(MetadataFilters.All), applies them in one call, and
     *          saves an editable DOCX suitable for RAG or chat ingestion.
     */
    static RedactionStatus redactBeforeLlmPipeline(
            String sourcePath,
            String outputPath,
            String personName) throws Exception {
        final Redactor redactor = new Redactor(sourcePath);
        try {
            Redaction[] redactions = new Redaction[] {
                    new ExactPhraseRedaction(personName, new ReplacementOptions("[NAME]")),
                    new RegexRedaction("\\d{2}\\s*\\d{2}[^\\d]*\\d{6}", new ReplacementOptions(Color.BLACK)),
                    new EraseMetadataRedaction(MetadataFilters.All)
            };
            RedactorChangeLog result = redactor.apply(redactions);
            if (result.getStatus() != RedactionStatus.Failed) {
                saveAsOriginalFormat(redactor, outputPath);
            }
            return result.getStatus();
        } finally {
            redactor.close();
        }
    }

    private static void saveAsOriginalFormat(Redactor redactor, String outputPath) throws Exception {
        RasterizationOptions rasterizationOptions = new RasterizationOptions();
        rasterizationOptions.setEnabled(false);
        FileOutputStream output = new FileOutputStream(outputPath);
        try {
            redactor.save(output, rasterizationOptions);
        } finally {
            output.close();
        }
    }
}
