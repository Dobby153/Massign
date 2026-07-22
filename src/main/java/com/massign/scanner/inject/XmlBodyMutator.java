package com.massign.scanner.inject;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class XmlBodyMutator {

    private XmlBodyMutator() {
    }

    public record MutationResult(boolean skipped, String skipReason, String mutatedBody) {
        static MutationResult ok(String body) {
            return new MutationResult(false, null, body);
        }

        static MutationResult skip(String reason) {
            return new MutationResult(true, reason, null);
        }
    }

    private record Segment(String tagName, String attributeName) {
        boolean isAttribute() {
            return attributeName != null;
        }
    }

    public static MutationResult tryInject(String xmlBody, String parameterName, String rawValue,
                                            String path, boolean overrideExisting, boolean createMissingPath) {
        Document document;
        try {
            document = parseHardened(xmlBody);
        } catch (Exception e) {
            return MutationResult.skip("Invalid or unsafe XML body: " + e.getMessage());
        }

        Element root = document.getDocumentElement();
        if (root == null) {
            return MutationResult.skip("XML body has no root element.");
        }

        List<Segment> segments;
        try {
            segments = parsePath((path == null || path.isBlank()) ? parameterName : path);
        } catch (IllegalArgumentException e) {
            return MutationResult.skip("Invalid path: " + e.getMessage());
        }

        Element parent = root;
        for (int i = 0; i < segments.size() - 1; i++) {
            parent = navigateOrCreate(document, parent, segments.get(i).tagName(), createMissingPath);
            if (parent == null) {
                return MutationResult.skip("Element \"" + segments.get(i).tagName()
                        + "\" not found and createMissingPath is disabled.");
            }
        }

        Segment last = segments.get(segments.size() - 1);
        if (last.isAttribute()) {
            Element target = navigateOrCreate(document, parent, last.tagName(), createMissingPath);
            if (target == null) {
                return MutationResult.skip("Element \"" + last.tagName()
                        + "\" not found and createMissingPath is disabled.");
            }
            if (target.hasAttribute(last.attributeName()) && !overrideExisting) {
                return MutationResult.skip("Attribute \"" + last.attributeName() + "\" already present and override is disabled.");
            }
            target.setAttribute(last.attributeName(), rawValue);
        } else {
            Element directChildMatch = firstDirectChild(parent, last.tagName());
            if (directChildMatch != null) {
                if (!overrideExisting) {
                    return MutationResult.skip("Element \"" + last.tagName() + "\" already present and override is disabled.");
                }
                directChildMatch.setTextContent(rawValue);
            } else {
                Element newElement = document.createElement(last.tagName());
                newElement.setTextContent(rawValue);
                parent.appendChild(newElement);
            }
        }

        return serialize(document);
    }

    private static Element navigateOrCreate(Document document, Element parent, String tagName, boolean createMissingPath) {
        Element child = firstDirectChild(parent, tagName);
        if (child != null) {
            return child;
        }
        if (!createMissingPath) {
            return null;
        }
        Element created = document.createElement(tagName);
        parent.appendChild(created);
        return created;
    }

    private static Element firstDirectChild(Element parent, String tagName) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i) instanceof Element el && el.getTagName().equals(tagName)) {
                return el;
            }
        }
        return null;
    }

    private static List<Segment> parsePath(String path) {
        List<Segment> result = new ArrayList<>();
        String[] tokens = path.split("\\.");
        for (String token : tokens) {
            if (token.isBlank()) {
                continue;
            }
            int atIndex = token.indexOf('@');
            if (atIndex >= 0) {
                String tagName = token.substring(0, atIndex);
                String attrName = token.substring(atIndex + 1);
                if (tagName.isBlank() || attrName.isBlank()) {
                    throw new IllegalArgumentException("invalid attribute segment \"" + token + "\"");
                }
                result.add(new Segment(tagName, attrName));
            } else {
                result.add(new Segment(token, null));
            }
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("path was blank");
        }
        return result;
    }

    private static Document parseHardened(String xmlBody) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(xmlBody.getBytes(StandardCharsets.UTF_8)));
    }

    private static MutationResult serialize(Document document) {
        try {
            TransformerFactory tf = TransformerFactory.newInstance();
            tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(writer));
            return MutationResult.ok(writer.toString());
        } catch (Exception e) {
            return MutationResult.skip("Failed to serialize mutated XML body: " + e.getMessage());
        }
    }
}
