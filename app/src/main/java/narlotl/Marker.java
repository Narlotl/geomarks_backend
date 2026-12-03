package narlotl;

import java.util.ArrayList;
import java.util.LinkedHashMap;

public class Marker {
    private static final char SPACE = ' ';

    private String pid;
    private LinkedHashMap<String, Object> variables = new LinkedHashMap<>();
    private ArrayList<LinkedHashMap<String, Object>> history = new ArrayList<>();

    // Keep track of variables in case they go across multiple lines
    private String currentField = "";
    private String currentValue = "";

    public Marker(String pid) {
        this.pid = pid;
    }

    public String getPid() {
        return this.pid;
    }

    private static double stringToCoordinate(String coordinate) {
        int index1 = coordinate.indexOf(App.SPACE);
        int index2 = coordinate.indexOf(App.SPACE, index1 + 1);

        int degrees = Integer.parseInt(coordinate.substring(0, index1));
        int minutes = Integer.parseInt(coordinate.substring(index1 + 1, index2));
        double seconds = Double.parseDouble(coordinate.substring(index2 + 1));

        return degrees + minutes / 60d + seconds / 3600;
    }

    private static double stringToNumber(String num) {
        return Double.parseDouble(
                num.substring(0, num.indexOf(App.SPACE)));
    }

    public void set(String field, String value) {
        // Custom behavior for certain fields
        if (field.endsWith("POSITION")) {
            int index1 = value.indexOf('(');

            String latString = value.substring(0, index1);
            double lat = stringToCoordinate(latString);
            if (value.charAt(index1 + 1) == 'S')
                lat = -lat;

            int index2 = value.lastIndexOf('(');
            String lonString = value.substring(index1 + 4, index2);
            double lon = stringToCoordinate(lonString);
            if (value.charAt(index2 + 1) == 'W')
                lon = -lon;

            this.variables.put("latitude", lat);
            this.variables.put("longitude", lon);

            return;
        } else if (field.startsWith("NAD 83")) {
            if (field.length() > 12) {
                // If there is an X Y Z variable, parse it, otherwise treat it as a regular
                // variable
                this.variables.put(field.substring(13).toLowerCase(), stringToNumber(value.replaceAll(",", "")));
                return;
            }
        } else if (field.endsWith("ELLIP HT")) {
            this.variables.put("ellipse_height", stringToNumber(value));
            return;
        } else if (field.equals("GEOID HEIGHT")) {
            this.variables.put("geoid_height", stringToNumber(value));
            return;
        } else if (field.equals("priority")) {
            this.variables.put("priority", value.equals("true"));
            return;
        }

        field = field.toLowerCase().replaceAll(" ", "_");

        if (field.equals(currentField)) {
            this.currentValue += " " + value;
            this.variables.put(currentField, currentValue);
        } else {
            this.currentField = field;
            this.currentValue = value;

            this.variables.put(field, value);
        }
    }

    public void addHistoryItem(String line) {
        LinkedHashMap<String, Object> historyItem = new LinkedHashMap(3);

        // Date
        int index = line.indexOf(SPACE);
        String dateString = line.substring(0, index);
        // Don't try to parse UNK date
        if (dateString.length() == 3)
            historyItem.put("date", dateString);
        else {
            int date = Integer.parseInt(dateString);
            // Convert date to DDMMYYYY
            if (date > 9999)
                // Date is in YYYYMMDD
                date = (date % 10000) * 10000 + date / 10000;
            historyItem.put("date", date);
        }

        // Reporter
        line = line.substring(index);
        index = line.lastIndexOf(SPACE);
        historyItem.put("reporter", line.substring(index + 1));

        // Condition
        line = line.substring(0, index);
        historyItem.put("condition", line.trim());

        this.history.add(historyItem);
        this.variables.put("history", this.history);
    }

    public LinkedHashMap<String, Object> getVariables() {
        return this.variables;
    }

    public String toString() {
        return this.pid + this.variables;
    }
}
