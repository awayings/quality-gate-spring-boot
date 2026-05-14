package com.example.qualitygate.coverage;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Parses JaCoCo XML report to extract coverage metrics per package/class.
 */
public class JacocoXmlParser {

    public Map<String, ScopeCoverage> parse(String jacocoXmlPath) throws IOException {
        File xmlFile = new File(jacocoXmlPath);
        if (!xmlFile.exists()) {
            throw new IOException("JaCoCo XML not found: " + jacocoXmlPath);
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(xmlFile);
            doc.getDocumentElement().normalize();

            // Aggregate by scope (package-level)
            Map<String, CoverageAccumulator> accumulators = new HashMap<>();

            NodeList packages = doc.getElementsByTagName("package");
            for (int i = 0; i < packages.getLength(); i++) {
                Element pkg = (Element) packages.item(i);
                String packageName = pkg.getAttribute("name");
                String scopeId = inferScope(packageName);

                accumulators.computeIfAbsent(scopeId, k -> new CoverageAccumulator());
                CoverageAccumulator acc = accumulators.get(scopeId);

                // Sum counters across all classes in this package
                NodeList counters = pkg.getElementsByTagName("counter");
                for (int j = 0; j < counters.getLength(); j++) {
                    Element counter = (Element) counters.item(j);
                    String type = counter.getAttribute("type");
                    int missed = Integer.parseInt(counter.getAttribute("missed"));
                    int covered = Integer.parseInt(counter.getAttribute("covered"));
                    acc.add(type, missed, covered);
                }
            }

            // Convert to ScopeCoverage with percentages
            Map<String, ScopeCoverage> result = new HashMap<>();
            for (var entry : accumulators.entrySet()) {
                result.put(entry.getKey(), entry.getValue().toScopeCoverage());
            }
            return result;

        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Failed to parse JaCoCo XML", e);
        }
    }

    /**
     * Map package name to coverage scope ID.
     * Customize this for your project structure.
     */
    private String inferScope(String packageName) {
        if (packageName.contains(".order.")) return "order-service";
        if (packageName.contains(".payment.")) return "payment-service";
        if (packageName.contains(".user.")) return "user-service";
        return "other";
    }

    /**
     * Accumulates coverage counters for a scope.
     */
    private static class CoverageAccumulator {
        int linesMissed, linesCovered;
        int methodsMissed, methodsCovered;
        int branchesMissed, branchesCovered;
        int instructionsMissed, instructionsCovered;

        void add(String type, int missed, int covered) {
            switch (type) {
                case "LINE" -> { linesMissed += missed; linesCovered += covered; }
                case "METHOD" -> { methodsMissed += missed; methodsCovered += covered; }
                case "BRANCH" -> { branchesMissed += missed; branchesCovered += covered; }
                case "INSTRUCTION" -> { instructionsMissed += missed; instructionsCovered += covered; }
            }
        }

        ScopeCoverage toScopeCoverage() {
            return new ScopeCoverage(
                percentage(linesCovered, linesMissed),
                percentage(methodsCovered, methodsMissed),
                percentage(instructionsCovered, instructionsMissed),
                percentage(branchesCovered, branchesMissed)
            );
        }

        double percentage(int covered, int missed) {
            int total = covered + missed;
            return total == 0 ? 0.0 : (covered * 100.0 / total);
        }
    }
}
