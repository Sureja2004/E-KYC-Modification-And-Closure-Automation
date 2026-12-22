package com.secmark.scrapper.api.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.File;
import java.net.JarURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.itextpdf.kernel.pdf.canvas.parser.listener.SimpleTextExtractionStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import com.secmark.scrapper.api.vo.TemplateVO;

/** Selects a company template from marker rules and metadata in discovered XML resources. */
public class TemplateFinder {
    private static final Logger logger = LoggerFactory.getLogger(TemplateFinder.class);
    private static final Pattern TEMPLATE_RESOURCE_NAME =
            Pattern.compile("(?i)^[a-z0-9_-]+_template\\.xml$");
    private static final List<String> TEMPLATE_RESOURCES = discoverTemplateResources();
    // DOM documents are kept per worker because DOM implementations are not thread safe.
    private static final ThreadLocal<List<Document>> WORKER_TEMPLATES = new ThreadLocal<>();

    public TemplateVO findTemplate(byte[] pdfBytes)
            throws ParserConfigurationException, SAXException, IOException {
        List<Document> templateDocuments = WORKER_TEMPLATES.get();
        if (templateDocuments == null) {
            templateDocuments = loadTemplateDocuments();
            WORKER_TEMPLATES.set(templateDocuments);
        }

        try (PdfReader reader = new PdfReader(new ByteArrayInputStream(pdfBytes));
             PdfDocument pdfDocument = new PdfDocument(reader)) {
            List<String> pageTexts = extractPageTexts(pdfDocument);

            // Explicit marker rules take precedence because they identify a specific form.
            TemplateMatch explicitMatch = null;
            for (Document document : templateDocuments) {
                TemplateMatch match = findByExplicitMarker(document, pageTexts);
                if (match != null && (explicitMatch == null || match.priority() > explicitMatch.priority())) {
                    explicitMatch = match;
                }
            }
            if (explicitMatch != null) {
                return explicitMatch.template();
            }

            // Nuvama's existing templates declare mainPageText but do not declare findTemplate
            // markers. Use that metadata as a fallback so its XML remains unchanged.
            TemplateVO fallback = findByTemplateMetadata(templateDocuments, pageTexts);
            if (fallback == null) {
                logger.info("No company template matched the PDF");
            }
            return fallback;
        }
    }

    private List<Document> loadTemplateDocuments()
            throws ParserConfigurationException, SAXException, IOException {
        List<Document> documents = new ArrayList<>();
        for (String resource : TEMPLATE_RESOURCES) {
            try (InputStream input = getClass().getResourceAsStream(resource)) {
                if (input == null) {
                    logger.warn("Template resource {} was not found on the classpath", resource);
                    continue;
                }
                DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                factory.setXIncludeAware(false);
                factory.setExpandEntityReferences(false);
                DocumentBuilder builder = factory.newDocumentBuilder();
                documents.add(builder.parse(input));
            }
        }
        return documents;
    }

    private static List<String> discoverTemplateResources() {
        Set<String> resourceNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) classLoader = TemplateFinder.class.getClassLoader();

        try {
            Enumeration<URL> roots = classLoader.getResources("");
            while (roots.hasMoreElements()) {
                URL root = roots.nextElement();
                if ("file".equalsIgnoreCase(root.getProtocol())) {
                    addTemplateFiles(Paths.get(root.toURI()), resourceNames);
                } else if ("jar".equalsIgnoreCase(root.getProtocol())) {
                    JarURLConnection connection = (JarURLConnection) root.openConnection();
                    addTemplateJarEntries(connection.getJarFile(), resourceNames);
                }
            }
        } catch (Exception exception) {
            logger.debug("Could not discover templates from classloader roots", exception);
        }

        String classPath = System.getProperty("java.class.path", "");
        for (String entry : classPath.split(Pattern.quote(File.pathSeparator))) {
            if (entry.isBlank()) continue;
            Path path = Paths.get(entry);
            if (Files.isDirectory(path)) {
                addTemplateFiles(path, resourceNames);
            } else if (Files.isRegularFile(path) && entry.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                try (JarFile jarFile = new JarFile(path.toFile())) {
                    addTemplateJarEntries(jarFile, resourceNames);
                } catch (IOException exception) {
                    logger.debug("Could not inspect classpath jar {} for templates", entry, exception);
                }
            }
        }

        if (resourceNames.isEmpty()) {
            // Keep the packaged application working if its classloader does not expose root entries.
            resourceNames.add("nuvama_template.xml");
            resourceNames.add("upstox_Template.xml");
            resourceNames.add("phonePe_Template.xml");
            resourceNames.add("bajaj_Template.xml");
            resourceNames.add("fyers_Template.xml");
        }
        List<String> resources = new ArrayList<>();
        for (String resourceName : resourceNames) resources.add("/" + resourceName);
        return resources;
    }

    private static void addTemplateFiles(Path directory, Set<String> resourceNames) {
        if (!Files.isDirectory(directory)) return;
        try (var paths = Files.list(directory)) {
            paths.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> TEMPLATE_RESOURCE_NAME.matcher(name).matches())
                    .forEach(resourceNames::add);
        } catch (IOException exception) {
            logger.debug("Could not scan template resource directory {}", directory, exception);
        }
    }

    private static void addTemplateJarEntries(JarFile jarFile, Set<String> resourceNames) {
        Enumeration<JarEntry> entries = jarFile.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (name.indexOf('/') < 0 && TEMPLATE_RESOURCE_NAME.matcher(name).matches()) {
                resourceNames.add(name);
            }
        }
    }

    private List<String> extractPageTexts(PdfDocument pdfDocument) {
        List<String> pageTexts = new ArrayList<>();
        for (int pageNumber = 1; pageNumber <= pdfDocument.getNumberOfPages(); pageNumber++) {
            String text = PdfTextExtractor.getTextFromPage(
                    pdfDocument.getPage(pageNumber), new SimpleTextExtractionStrategy());
            pageTexts.add(normalize(text));
        }
        return pageTexts;
    }

    private TemplateMatch findByExplicitMarker(Document document, List<String> pageTexts) {
        NodeList markers = document.getElementsByTagName("findTemplate");
        TemplateMatch bestMatch = null;
        for (int markerIndex = 0; markerIndex < markers.getLength(); markerIndex++) {
            NamedNodeMap attributes = markers.item(markerIndex).getAttributes();
            Node pageAttribute = attributes.getNamedItem("page");
            Node textAttribute = attributes.getNamedItem("text");
            Node regexAttribute = attributes.getNamedItem("regex");
            Node nameAttribute = attributes.getNamedItem("templateName");
            Node priorityAttribute = attributes.getNamedItem("priority");
            if (pageAttribute == null || nameAttribute == null
                    || (textAttribute == null && regexAttribute == null)) {
                logger.warn("Ignoring an incomplete findTemplate marker");
                continue;
            }

            int priority = 0;
            if (priorityAttribute != null) {
                try {
                    priority = Integer.parseInt(priorityAttribute.getNodeValue().trim());
                } catch (NumberFormatException exception) {
                    logger.warn("Ignoring findTemplate marker with invalid priority {}",
                            priorityAttribute.getNodeValue());
                    continue;
                }
            }

            String markerText = textAttribute == null ? "" : normalize(textAttribute.getNodeValue());
            Node requiredDocumentRegex = attributes.getNamedItem("requireDocumentRegex");
            if (requiredDocumentRegex != null) {
                try {
                    Pattern requiredPattern = Pattern.compile(requiredDocumentRegex.getNodeValue(),
                            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
                    if (pageTexts.stream().noneMatch(page -> requiredPattern.matcher(page).find())) {
                        continue;
                    }
                } catch (IllegalArgumentException exception) {
                    logger.warn("Ignoring findTemplate marker with invalid document regex for template {}",
                            nameAttribute.getNodeValue(), exception);
                    continue;
                }
            }
            Node requiredDocumentText = attributes.getNamedItem("requireDocumentText");
            if (requiredDocumentText != null) {
                String requiredText = normalize(requiredDocumentText.getNodeValue());
                if (requiredText.isEmpty() || pageTexts.stream().noneMatch(page -> page.contains(requiredText))) {
                    continue;
                }
            }
            Pattern markerRegex = null;
            if (regexAttribute != null) {
                try {
                    markerRegex = Pattern.compile(regexAttribute.getNodeValue(),
                            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
                } catch (IllegalArgumentException exception) {
                    logger.warn("Ignoring findTemplate marker with invalid regex for template {}",
                            nameAttribute.getNodeValue(), exception);
                    continue;
                }
            }
            Node excludeTextAttribute = attributes.getNamedItem("excludeText");
            String excludeText = excludeTextAttribute == null
                    ? "" : normalize(excludeTextAttribute.getNodeValue());

            String configuredPage = pageAttribute.getNodeValue().trim();
            List<String> candidatePages = new ArrayList<>();
            if ("ANY".equalsIgnoreCase(configuredPage)) {
                candidatePages.addAll(pageTexts);
            } else {
                int pageNumber;
                try {
                    pageNumber = Integer.parseInt(configuredPage);
                } catch (NumberFormatException exception) {
                    logger.warn("Ignoring findTemplate marker with invalid page {}", configuredPage);
                    continue;
                }
                if (pageNumber < 1 || pageNumber > pageTexts.size()) continue;
                candidatePages.add(pageTexts.get(pageNumber - 1));
            }

            for (String pageText : candidatePages) {
                boolean markerMatches = (!markerText.isEmpty() && pageText.contains(markerText))
                        || (markerRegex != null && markerRegex.matcher(pageText).find());
                if (markerMatches
                        && (excludeText.isEmpty() || !pageText.contains(excludeText))) {
                    TemplateVO match = createTemplateVO(document, nameAttribute.getNodeValue());
                    if (match != null && (bestMatch == null || priority > bestMatch.priority())) {
                        bestMatch = new TemplateMatch(match, priority);
                    }
                    break;
                }
            }
        }
        return bestMatch;
    }

    private record TemplateMatch(TemplateVO template, int priority) {}

    private TemplateVO findByTemplateMetadata(List<Document> documents, List<String> pageTexts) {
        TemplateVO bestMatch = null;
        int bestScore = 0;
        for (Document document : documents) {
            NodeList templates = document.getElementsByTagName("template");
            for (int index = 0; index < templates.getLength(); index++) {
                Node templateNode = templates.item(index);
                NamedNodeMap attributes = templateNode.getAttributes();
                Node markerOnly = attributes.getNamedItem("markerOnly");
                if (markerOnly != null && Boolean.parseBoolean(markerOnly.getNodeValue())) {
                    continue;
                }
                Node name = attributes.getNamedItem("name");
                Node mainPageText = attributes.getNamedItem("mainPageText");
                if (name == null || mainPageText == null) {
                    continue;
                }

                String mainMarker = normalize(mainPageText.getNodeValue());
                if (mainMarker.isEmpty() || !containsOnAnyPage(pageTexts, mainMarker)) {
                    continue;
                }

                int score = 1 + scoreVerifyTextRules(templateNode, pageTexts);
                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = createTemplateVO(document, name.getNodeValue());
                }
            }
        }
        return bestMatch;
    }

    private int scoreVerifyTextRules(Node templateNode, List<String> pageTexts) {
        int score = 0;
        Set<String> matchedMarkers = new HashSet<>();
        NodeList rules = ((org.w3c.dom.Element) templateNode).getElementsByTagName("rule");
        for (int ruleIndex = 0; ruleIndex < rules.getLength(); ruleIndex++) {
            Node rule = rules.item(ruleIndex);
            NamedNodeMap attributes = rule.getAttributes();
            Node verifyText = attributes.getNamedItem("verifyText");
            if (verifyText != null) {
                String marker = normalize(verifyText.getNodeValue());
                if (marker.isEmpty()) {
                    continue;
                }
                Node pageNumber = attributes.getNamedItem("pageNumber");
                boolean found;
                if (pageNumber != null) {
                    try {
                        int pageIndex = Integer.parseInt(pageNumber.getNodeValue()) - 1;
                        found = pageIndex >= 0 && pageIndex < pageTexts.size()
                                && pageTexts.get(pageIndex).contains(marker);
                    } catch (NumberFormatException exception) {
                        found = containsOnAnyPage(pageTexts, marker);
                    }
                } else {
                    found = containsOnAnyPage(pageTexts, marker);
                }
                if (found && matchedMarkers.add(marker)) {
                    score++;
                }
            }
        }
        return score;
    }

    private boolean containsOnAnyPage(List<String> pageTexts, String marker) {
        for (String pageText : pageTexts) {
            if (pageText.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim()
                .toLowerCase(Locale.ROOT);
    }

    private TemplateVO createTemplateVO(Document document, String templateName) {
        NodeList templates = document.getElementsByTagName("template");
        for (int index = 0; index < templates.getLength(); index++) {
            Node templateNode = templates.item(index);
            NamedNodeMap attributes = templateNode.getAttributes();
            Node name = attributes.getNamedItem("name");
            if (name == null || !templateName.equals(name.getNodeValue())) {
                continue;
            }

            TemplateVO templateVO = new TemplateVO();
            templateVO.setTemplate(templateNode);
            templateVO.setTemplateName(name.getNodeValue());
            Node proofInfoLastPageText = attributes.getNamedItem("proofInfoLastPageText");
            Node proofInfoStartIndex = attributes.getNamedItem("proofInfoPageStartIndex");
            Node mainPageText = attributes.getNamedItem("mainPageText");
            if (proofInfoLastPageText != null) {
                templateVO.setProofInfoLastPageText(proofInfoLastPageText.getNodeValue());
            }
            if (proofInfoStartIndex != null) {
                try {
                    templateVO.setProofInfoPageStartIndex(
                            Integer.parseInt(proofInfoStartIndex.getNodeValue()));
                } catch (NumberFormatException exception) {
                    logger.warn("Ignoring invalid proofInfoPageStartIndex for template {}", templateName);
                }
            }
            if (mainPageText != null) {
                templateVO.setMainPageText(mainPageText.getNodeValue());
            }
            return templateVO;
        }
        logger.warn("Template {} referenced by a marker was not found", templateName);
        return null;
    }
}
