package narlotl;

import java.util.ArrayList;
import java.util.LinkedHashMap;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.BulkWriter;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.WriteResult;

public class App {

    // Character constants
    private static final char NEW_LINE = '\n';
    protected static final char SPACE = ' ';
    private static final char EXCLAMATION = '!';
    private static final char APOSTROPHE = '\'';
    protected static final char ASTERISK = '*';
    private static final char PLUS = '+';
    private static final char DASH = '-';
    private static final char PERIOD = '.';
    private static final char COLON = ':';
    private static final char SEMICOLON = ';';
    protected static final char UNDERSCORE = '_';

    private static byte[] buf;
    private static int i = 0;

    private static void skipToChar(char target) {
        while (i < buf.length && buf[i] != target)
            i++;
    }

    private static void skipChar(char skip) {
        while (i < buf.length && buf[i] == skip)
            i++;
    }

    private static void printN(int n) {
        for (int j = i; j < i + n; j++) {
            System.out.print((char) buf[j]);
            if (buf[j] == NEW_LINE)
                return;
        }
        System.out.println();
    }

    private static String getField() {
        int start = i, length = 0;
        while (buf[start + length] != DASH && buf[start + length] != COLON) {
            length++;
            // If the line doesn't contain a variable, skip it
            if (buf[start + length] == NEW_LINE)
                return null;
        }
        i += length + 1; // Move cursor to start of variable value
        if (buf[i] == DASH)
            // Don't return non-text value
            return null;
        // Move to end of text
        while (buf[start + length - 1] == SPACE)
            length--;

        if (length <= 0)
            return null;

        // Create string for field
        byte[] fieldBuf = new byte[length];
        for (int j = 0; j < length; j++)
            fieldBuf[j] = buf[start + j];

        return new String(fieldBuf);
    }

    private static String getValue() {
        // Go to text start
        skipChar(SPACE);

        // Go to end of line
        int length = 0;
        while (i + length < buf.length && buf[i + length] != NEW_LINE)
            length++;

        if (length == 0)
            return null;

        // Create string for value
        byte[] valueBuf = new byte[length];
        for (int j = 0; j < length; j++)
            valueBuf[j] = buf[i + j];

        return new String(valueBuf);
    }

    private static String getLine() {
        // Skip to text
        skipChar(SPACE);

        int length = 0;
        while (i + length < buf.length && buf[i + length] != NEW_LINE)
            length++;

        if (length == 0)
            return null;

        // Create string for line
        byte[] lineBuf = new byte[length];
        for (int j = 0; j < length; j++)
            lineBuf[j] = buf[i + j];

        return new String(lineBuf);
    }

    private static boolean stringPresent(String str) {
        for (int j = 0; j < str.length(); j++)
            if (str.charAt(j) != buf[i + j])
                return false;

        return true;
    }

    private static int markerCount = 0, markersWritten = 0;

    public static void main(String[] args) throws Exception, IOException, InterruptedException {
        if (args.length < 1) {
            System.out.println("Please provide a two-letter state code.");
            return;
        }

        // Connect to database
        FirestoreOptions.Builder optionsBuilder = FirestoreOptions.getDefaultInstance().toBuilder();
        if (args.length == 1) {
            optionsBuilder.setEmulatorHost("localhost:8080");
            System.out.println(
                    "Running on local emulator. Add a second argument with any value to run on production database.");
        } else
            System.out.println("Running on production database");
        Firestore db = optionsBuilder.build().getService();
        CollectionReference collection = db.collection("markers");
        BulkWriter writer = db.bulkWriter();
        // Log write progress
        writer.addWriteResultListener((DocumentReference doc, WriteResult result) -> {
            markersWritten++;
            System.out.println(
                    100 * markersWritten / markerCount + "% written (" + markersWritten + "/" + markerCount + ")");
        });
        System.out.println("Connected to database");

        // Get list of priority markers
        ArrayList<String> priorityMarkers = new ArrayList<>();
        try (BufferedReader reader = Files
                .newBufferedReader(Path.of("/home/elias/Programming/survey_markers/priority_markers.csv"))) {
            reader.readLine(); // Skip header
            String line = null;
            while ((line = reader.readLine()) != null)
                priorityMarkers.add(line);
            System.out.println(Integer.toString(priorityMarkers.size()) + " priority markers");
        } catch (IOException e) {
            System.err.println(e);
        }

        // Get datasheet
        HttpClient client = HttpClient.newBuilder().build();
        System.out.println("Downloading datasheet");
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://geodesy.noaa.gov/pub/DS_ARCHIVE/DataSheets/" + args[0] + ".ZIP"))
                .build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        InputStream stream = response.body();
        System.out.println("Datasheet downloaded");

        // Decompress datasheet
        ZipInputStream decompress = new ZipInputStream(stream);
        ZipEntry file = decompress.getNextEntry();
        int length = (int) file.getSize();
        buf = new byte[length];
        int read, offset = 0;
        while ((read = decompress.read(buf, offset, length - offset)) > 0)
            offset += read;
        decompress.close();

        // Skip to beginning of data
        skipToChar(ASTERISK);
        i -= 9;

        // Parse datasheet
        Marker marker = null;
        boolean historyHeader = false;
        boolean readingDescription = false;
        while (true) {
            // Continue to next line
            skipToChar(NEW_LINE);
            // Skip PID
            if (readingDescription) {
                i += 2;
                if (stringPresent(marker.getPid()))
                    i += 6;
                else {
                    // Marker's datasheet has ended
                    markerCount++;
                    // Add new marker to database
                    writer.set(collection.document(marker.getPid()), marker.getVariables());

                    historyHeader = false;
                    readingDescription = false;

                    continue;
                }
            } else
                i += 8;
            // Skip to text
            skipChar(SPACE);

            if (i >= buf.length)
                break;

            byte firstChar = buf[i];
            if (firstChar == NEW_LINE /* empty line */ || firstChar == PERIOD /* comment line */)
                continue;

            // Check for new marker (indicated by 71 asterisks)
            if (firstChar == ASTERISK) {
                boolean newMarker = true;
                for (int j = 1; j <= 70; j++)
                    if (buf[i + j] != ASTERISK) {
                        newMarker = false;
                        break;
                    }

                if (newMarker) {
                    byte[] pidBuf = new byte[6];
                    for (int j = 0; j < 6; j++)
                        pidBuf[j] = buf[i - 7 + j];

                    final String pid = new String(pidBuf);
                    marker = new Marker(pid);
                    final boolean priority = priorityMarkers.contains(pid);
                    if (priority) {
                        priorityMarkers.remove(pid);
                        marker.set("priority", "true");
                    } else
                        marker.set("priority", "false");

                    continue;
                }
            }

            byte c = buf[i];
            if (c == EXCLAMATION || c == APOSTROPHE || c == PLUS || c == SEMICOLON || c == UNDERSCORE) {
                // Move one forward if variable starts with non-text character
                i++;
                if (c == APOSTROPHE) {
                    readingDescription = true;
                    String line = getLine();
                    if (line != null)
                        marker.set("DESCRIPTION", line);
                    continue;
                }
            }

            String field = getField();
            if (field == null)
                continue;

            if (field.equals("HISTORY")) {
                // Skip the header for history
                if (historyHeader)
                    marker.addHistoryItem(getLine());
                else
                    historyHeader = true;
            } else
                marker.set(field, getValue());
        }

        writer.close();
        db.close();
    }
}
