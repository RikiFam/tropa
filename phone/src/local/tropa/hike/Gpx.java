package local.tropa.hike;

import java.io.*;
import java.util.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

final class Gpx extends DefaultHandler {
    private final List<Route.Point> track = new ArrayList<>(), route = new ArrayList<>();
    private final ArrayDeque<String> stack = new ArrayDeque<>();
    private final StringBuilder title = new StringBuilder();
    private boolean newSegment, naming;

    static Route read(InputStream source, String file) throws Exception {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        Gpx parser = new Gpx();
        // Android's SAX implementation lacks some of the desktop DTD flags. Reject
        // declarations before feeding any data to either parser, including across reads.
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] chunk = new byte[16384];
        String prev = "";
        for (int n; (n=source.read(chunk)) != -1;) {
            if (bytes.size() + n > 24*1024*1024) throw new IllegalArgumentException("GPX больше 24 МБ");
            String scan = prev + new String(chunk,0,n,java.nio.charset.StandardCharsets.ISO_8859_1);
            if (scan.indexOf(0) >= 0 || scan.contains("<!DOCTYPE")) throw new IllegalArgumentException("Нужен GPX в UTF-8 без DTD");
            prev = scan.substring(Math.max(0,scan.length()-10));
            bytes.write(chunk,0,n);
        }
        InputSource input = new InputSource(new ByteArrayInputStream(bytes.toByteArray()));
        input.setEncoding("UTF-8");
        factory.newSAXParser().parse(input, parser);
        String name = parser.title.toString().trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) name = file.replaceFirst("(?i)\\.gpx$", "");
        if (parser.track.isEmpty() && parser.route.isEmpty()) throw new IllegalArgumentException("Нужен трек или маршрут GPX, а не отдельные метки");
        return new Route(name, parser.track.isEmpty() ? parser.route : parser.track);
    }

    @Override public InputSource resolveEntity(String publicId, String systemId) throws SAXException {
        throw new SAXException("Внешние данные недопустимы");
    }

    @Override public void startElement(String uri, String local, String qName, Attributes attr) throws SAXException {
        if (stack.size() > 64 || (stack.isEmpty() && !local.equals("gpx"))) throw new SAXException("Формат GPX");
        String parent = stack.peek();
        boolean trk = local.equals("trkpt") && "trkseg".equals(parent);
        boolean rte = local.equals("rtept") && "rte".equals(parent);
        if (local.equals("trkseg") || local.equals("rte")) newSegment = true;
        if (local.equals("name") && ("trk".equals(parent) || "rte".equals(parent)) && title.length()==0) naming=true;
        if (trk || rte) {
            List<Route.Point> pts = trk ? track : route;
            if (pts.size() >= Route.LIMIT) throw new IllegalArgumentException("В треке больше 100 000 точек");
            try {
                double lat = Double.parseDouble(attr.getValue("lat"));
                double lon = Double.parseDouble(attr.getValue("lon"));
                pts.add(new Route.Point(lat, lon, newSegment));
            } catch (NullPointerException | NumberFormatException bad) {
                throw new SAXException("Некорректная точка");
            }
            newSegment = false;
        }
        stack.push(local);
    }

    @Override public void characters(char[] ch, int index, int n) {
        if (naming && title.length() < 80) title.append(ch,index,Math.min(n,80-title.length()));
    }

    @Override public void endElement(String uri, String local, String qName) {
        if (local.equals("name")) naming=false;
        stack.pop();
    }
}
