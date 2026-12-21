package com.Looka.jeane.skills;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;
import com.Looka.jeane.memory.SafFoldersStore;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Safe SAF-based device file search skill (zero broad storage permissions).
 * Searches user-authorized folders strictly on a background ExecutorService,
 * reusing AppMatcher's trilingual normalization & candidate expansion.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public class FileSearchSkill implements Skill {

    private static final int MAX_DEPTH = 3;
    private static final int MAX_VISITED = 400;
    private static final int MAX_RESULTS = 25;

    private static final String[] DOCUMENT_PROJECTION = new String[]{
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
    };

    private static final Pattern EN_SEARCH_PATTERN = Pattern.compile(
        "(?:find|search(?:\\s+for)?|locate|look\\s+for|where\\s+is)\\s+(?:the\\s+|my\\s+|a\\s+)?(?:files?|docs?|documents?|pdf)\\s*(?:named|called|about|for)?\\s*(.*)",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AR_SEARCH_PATTERN = Pattern.compile(
        "(?:ابحث عن|ابحثي عن|بحث عن|دور على|دوري على|اين|أين|فين|اعرض|اعرضي|هات)\\s+(?:ال)?(?:ملف|ملفات|مستند|مستندات)\\s*(?:باسم|عن)?\\s*(.*)"
    );

    public static final class SearchRequest {
        public final String query;
        public final String extensionFilter; // e.g. "pdf", "jpg", or ""
        public final boolean recentOnly;
        public final String displayLabel;

        public SearchRequest(String query, String extensionFilter, boolean recentOnly, String displayLabel) {
            this.query = query != null ? query.trim() : "";
            this.extensionFilter = extensionFilter != null ? extensionFilter.toLowerCase(Locale.ROOT).trim() : "";
            this.recentOnly = recentOnly;
            this.displayLabel = displayLabel != null ? displayLabel : "";
        }
    }

    public static final class FileEntry {
        public final Uri uri;
        public final String displayName;
        public final String mimeType;
        public final long sizeBytes;
        public final long lastModifiedMs;
        public final String folderName;
        public final int score;

        public FileEntry(
            Uri uri,
            String displayName,
            String mimeType,
            long sizeBytes,
            long lastModifiedMs,
            String folderName,
            int score
        ) {
            this.uri = uri;
            this.displayName = displayName != null ? displayName : "";
            this.mimeType = mimeType != null ? mimeType : "application/octet-stream";
            this.sizeBytes = Math.max(0L, sizeBytes);
            this.lastModifiedMs = Math.max(0L, lastModifiedMs);
            this.folderName = folderName != null ? folderName : "";
            this.score = score;
        }
    }

    public interface SearchCallback {
        void onResults(List<FileEntry> results, boolean noFoldersConfigured);
    }

    private SafFoldersStore foldersStore;
    private boolean pendingAddFolder = false;
    private SearchRequest pendingSearch = null;

    public void attachFoldersStore(SafFoldersStore store) {
        this.foldersStore = store;
    }

    public boolean consumePendingAddFolderRequest() {
        boolean val = pendingAddFolder;
        pendingAddFolder = false;
        return val;
    }

    public SearchRequest consumePendingSearchRequest() {
        SearchRequest req = pendingSearch;
        pendingSearch = null;
        return req;
    }

    public String getName() {
        return "FileSearchSkill";
    }

    @Override
    public boolean canHandle(String normalized) {
        return canHandleRaw(null, normalized);
    }

    public boolean canHandleRaw(String rawCommand, String normalized) {
        if (normalized == null || normalized.trim().isEmpty()) return false;
        if (isAddFolderCommand(normalized)) return true;
        if (isRecentFilesCommand(normalized)) return true;
        return extractSearchQuery(rawCommand, normalized) != null;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalized, AppLanguage language) {
        pendingAddFolder = false;
        pendingSearch = null;

        if (isAddFolderCommand(normalized)) {
            pendingAddFolder = true;
            return text(
                language,
                "اختر المجلد الذي تريد السماح لـ JEANNE بالبحث فيه (مثل Download أو Documents).",
                "Choose a folder to let JEANNE search (such as Download or Documents).",
                "JEANNEが検索できるフォルダ（DownloadやDocumentsなど）を選択してください。"
            );
        }

        SearchRequest req = buildSearchRequest(rawCommand, normalized);
        if (req == null) {
            return text(
                language,
                "لم أفهم اسم الملف المطلوب. جرّب: «ابحث عن ملف تقرير» أو «آخر ملفات PDF».",
                "Tell me which file to look for, e.g. \"find file report\" or \"recent PDFs\".",
                "探したいファイル名を教えてください（例：「ファイルを探して レポート」「最近のPDF」）。"
            );
        }

        if (foldersStore == null || foldersStore.isEmpty()) {
            pendingSearch = req;
            pendingAddFolder = true;
            return text(
                language,
                "لم تضف أي مجلد للبحث بعد. اختر مجلداً مرة واحدة (مثل Download أو Documents) وسأبحث لك فيه فوراً.",
                "No folders added yet. Pick a folder once (like Download or Documents) and I'll search it right away.",
                "検索用フォルダが未登録です。DownloadやDocumentsなどのフォルダを一度選ぶとすぐに検索します。"
            );
        }

        pendingSearch = req;
        if (!req.extensionFilter.isEmpty()) {
            return text(
                language,
                "جاري البحث عن ملفات " + req.extensionFilter.toUpperCase(Locale.ROOT) + " في مجلداتك...",
                "Searching your folders for " + req.extensionFilter.toUpperCase(Locale.ROOT) + " files...",
                req.extensionFilter.toUpperCase(Locale.ROOT) + "ファイルを検索しています..."
            );
        }
        return text(
            language,
            "جاري البحث في مجلداتك عن «" + (req.displayLabel.isEmpty() ? "الملفات" : req.displayLabel) + "»...",
            "Searching your folders for \"" + (req.displayLabel.isEmpty() ? "files" : req.displayLabel) + "\"...",
            "フォルダ内を検索しています..."
        );
    }

    private boolean isAddFolderCommand(String normalized) {
        return CommandText.containsAnyPhrase(
            normalized,
            "اضف مجلد", "أضف مجلد", "اضافه مجلد", "مجلد ملفات", "اختيار مجلد", "اختر مجلد",
            "add folder", "add a folder", "add files folder", "select folder", "pick folder", "authorize folder",
            "フォルダを追加", "フォルダ追加", "フォルダを選択", "フォルダを選ぶ"
        );
    }

    private boolean isRecentFilesCommand(String normalized) {
        return CommandText.containsAnyPhrase(
            normalized,
            "اخر ملفات pdf", "آخر ملفات pdf", "احدث ملفات pdf", "أحدث ملفات pdf",
            "اخر ملفات", "آخر ملفات", "احدث الملفات", "ملفات pdf",
            "recent pdf", "recent pdfs", "latest pdf", "latest pdfs", "recent files", "latest files",
            "最近のpdf", "最新のpdf", "最近のファイル", "最新のファイル"
        );
    }

    private SearchRequest buildSearchRequest(String rawCommand, String normalized) {
        if (isRecentFilesCommand(normalized)) {
            boolean wantPdf = normalized.contains("pdf");
            return new SearchRequest(
                "",
                wantPdf ? "pdf" : "",
                true,
                wantPdf ? "PDF" : ""
            );
        }
        String query = extractSearchQuery(rawCommand, normalized);
        if (query == null) return null;
        String clean = query.trim();
        String lower = clean.toLowerCase(Locale.ROOT);
        if (lower.equals("pdf") || lower.equals("pdfs")) {
            return new SearchRequest("", "pdf", true, "PDF");
        }
        String ext = "";
        if (lower.endsWith(" pdf") || lower.endsWith(".pdf")) {
            ext = "pdf";
        } else if (lower.endsWith(" jpg") || lower.endsWith(" png") || lower.endsWith(" image")) {
            ext = "";
        }
        return new SearchRequest(clean, ext, false, clean);
    }

    private String extractSearchQuery(String rawCommand, String normalized) {
        String source = (rawCommand != null && !rawCommand.trim().isEmpty())
            ? rawCommand.trim()
            : normalized.trim();
        String normTrim = normalized.trim();

        // Guard: never collide with web searches or unrelated sentences
        if (CommandText.containsAnyPhrase(
                normalized,
                "في جوجل", "في قوقل", "في الانترنت", "على الانترنت", "في الويب", "على الويب",
                "on google", "on the web", "youtube", "يوتيوب")) {
            return null;
        }

        Matcher arM = AR_SEARCH_PATTERN.matcher(normTrim);
        if (arM.find()) {
            String q = arM.group(1);
            return q != null ? q.trim() : "";
        }

        Matcher enM = EN_SEARCH_PATTERN.matcher(source);
        if (enM.find()) {
            String q = enM.group(1);
            return q != null ? q.trim() : "";
        }

        // Japanese explicit file search triggers
        String[] jaMarkers = new String[]{
            "ファイルを探して", "ファイルを検索", "ファイル検索", "書類を探して", "pdfを探して", "PDFを探して"
        };
        for (int i = 0; i < jaMarkers.length; i++) {
            String marker = jaMarkers[i];
            int idx = source.indexOf(marker);
            if (idx >= 0) {
                String before = source.substring(0, idx).trim();
                String after = source.substring(idx + marker.length()).trim();
                String candidate = !after.isEmpty() ? after : before;
                if (marker.toLowerCase(Locale.ROOT).contains("pdf") && candidate.isEmpty()) {
                    return "pdf";
                }
                return candidate.replace("の", " ").trim();
            }
        }
        return null;
    }

    /**
     * Executes SAF directory traversal strictly on the supplied background ExecutorService.
     * Results are delivered on the main thread.
     */
    public static void searchInBackground(
        final Context context,
        final SafFoldersStore store,
        final SearchRequest request,
        final ExecutorService executor,
        final SearchCallback callback
    ) {
        if (callback == null || context == null || executor == null) return;
        final Context appCtx = context.getApplicationContext();
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        final List<SafFoldersStore.FolderEntry> folders = store != null
            ? store.getFolders()
            : new ArrayList<SafFoldersStore.FolderEntry>();

        if (folders.isEmpty()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    callback.onResults(new ArrayList<FileEntry>(), true);
                }
            });
            return;
        }

        executor.execute(new Runnable() {
            @Override
            public void run() {
                final List<FileEntry> matches = runTraversal(appCtx, folders, request);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResults(matches, false);
                    }
                });
            }
        });
    }

    private static List<FileEntry> runTraversal(
        Context context,
        List<SafFoldersStore.FolderEntry> folders,
        SearchRequest request
    ) {
        List<FileEntry> matches = new ArrayList<FileEntry>();
        String rawQuery = request != null ? request.query : "";
        String normQuery = CommandText.normalize(rawQuery).trim();
        List<String> candidates = normQuery.isEmpty()
            ? new ArrayList<String>()
            : AppMatcher.expandCandidates(normQuery);
        String extFilter = request != null ? request.extensionFilter : "";
        boolean recentOnly = request != null && request.recentOnly;

        ContentResolver resolver = context.getContentResolver();
        int[] visitedCount = new int[]{0};

        for (int i = 0; i < folders.size(); i++) {
            SafFoldersStore.FolderEntry folder = folders.get(i);
            if (visitedCount[0] >= MAX_VISITED) break;
            try {
                Uri treeUri = folder.getUri();
                String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
                walkTree(
                    resolver,
                    treeUri,
                    rootDocId,
                    folder.displayName,
                    0,
                    visitedCount,
                    candidates,
                    extFilter,
                    recentOnly,
                    matches
                );
            } catch (RuntimeException ignored) {
                // Skip revoked or unreadable tree safely without crashing.
            }
        }

        Collections.sort(matches, new Comparator<FileEntry>() {
            @Override
            public int compare(FileEntry a, FileEntry b) {
                if (b.score != a.score) return b.score - a.score;
                return Long.compare(b.lastModifiedMs, a.lastModifiedMs);
            }
        });

        if (matches.size() > MAX_RESULTS) {
            return new ArrayList<FileEntry>(matches.subList(0, MAX_RESULTS));
        }
        return matches;
    }

    private static void walkTree(
        ContentResolver resolver,
        Uri treeUri,
        String parentDocId,
        String folderName,
        int depth,
        int[] visitedCount,
        List<String> candidates,
        String extFilter,
        boolean recentOnly,
        List<FileEntry> matches
    ) {
        if (depth > MAX_DEPTH || visitedCount[0] >= MAX_VISITED) return;
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        Cursor cursor = null;
        try {
            cursor = resolver.query(childrenUri, DOCUMENT_PROJECTION, null, null, null);
            if (cursor == null) return;
            while (cursor.moveToNext() && visitedCount[0] < MAX_VISITED) {
                visitedCount[0]++;
                String docId = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                long size = cursor.isNull(3) ? 0L : cursor.getLong(3);
                long lastMod = cursor.isNull(4) ? 0L : cursor.getLong(4);
                if (docId == null || name == null) continue;

                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (depth < MAX_DEPTH) {
                        walkTree(
                            resolver,
                            treeUri,
                            docId,
                            folderName,
                            depth + 1,
                            visitedCount,
                            candidates,
                            extFilter,
                            recentOnly,
                            matches
                        );
                    }
                    continue;
                }

                if (!extFilter.isEmpty()) {
                    String lowerName = name.toLowerCase(Locale.ROOT);
                    String lowerMime = mime != null ? mime.toLowerCase(Locale.ROOT) : "";
                    boolean matchesExt = lowerName.endsWith("." + extFilter) || lowerMime.contains(extFilter);
                    if (!matchesExt) continue;
                }

                int score = scoreFileName(name, candidates, recentOnly);
                if (score > 0) {
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    matches.add(new FileEntry(docUri, name, mime, size, lastMod, folderName, score));
                }
            }
        } catch (RuntimeException ignored) {
            // Skip unreadable folder nodes safely.
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private static int scoreFileName(String displayName, List<String> candidates, boolean recentOnly) {
        if (candidates.isEmpty() || recentOnly) {
            return 50;
        }
        String normName = CommandText.normalize(displayName).trim();
        String compactName = normName.replace(" ", "");
        String latinName = AppMatcher.transliterateArabicToLatin(normName);

        int best = 0;
        for (int i = 0; i < candidates.size(); i++) {
            String q = candidates.get(i);
            if (q == null || q.isEmpty()) continue;
            if (q.equals("pdf") && displayName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                best = Math.max(best, 90);
                continue;
            }
            String compactQ = q.replace(" ", "");
            if (normName.equals(q) || (!compactQ.isEmpty() && compactName.equals(compactQ))) {
                best = Math.max(best, 100);
            } else if ((" " + normName + " ").contains(" " + q + " ")) {
                best = Math.max(best, 90);
            } else if (normName.contains(q) || (!compactQ.isEmpty() && compactName.contains(compactQ))) {
                best = Math.max(best, 78);
            } else if (!latinName.isEmpty() && q.length() >= 3 && latinName.contains(q)) {
                best = Math.max(best, 70);
            } else {
                String[] tokens = q.split("\\s+");
                int matched = 0;
                for (int t = 0; t < tokens.length; t++) {
                    if (tokens[t].length() >= 2 && normName.contains(tokens[t])) {
                        matched++;
                    }
                }
                if (tokens.length > 0 && matched > 0) {
                    int tokenScore = 45 + (matched * 25 / tokens.length);
                    best = Math.max(best, tokenScore);
                }
            }
        }
        return best;
    }

    public static boolean isImageFile(FileEntry entry) {
        if (entry == null) return false;
        String mime = entry.mimeType.toLowerCase(Locale.ROOT);
        if (mime.startsWith("image/")) return true;
        String name = entry.displayName.toLowerCase(Locale.ROOT);
        return name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp");
    }

    public static boolean isTextFile(FileEntry entry) {
        if (entry == null) return false;
        String mime = entry.mimeType.toLowerCase(Locale.ROOT);
        if (mime.startsWith("text/") || mime.contains("json") || mime.contains("xml")) return true;
        String name = entry.displayName.toLowerCase(Locale.ROOT);
        return name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".csv")
            || name.endsWith(".json") || name.endsWith(".java") || name.endsWith(".xml")
            || name.endsWith(".log") || name.endsWith(".kt");
    }

    public static String readTextPreview(Context context, Uri uri, int maxChars) {
        if (context == null || uri == null) return "";
        InputStream in = null;
        BufferedReader reader = null;
        try {
            in = context.getContentResolver().openInputStream(uri);
            if (in == null) return "";
            reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[1024];
            int read;
            while ((read = reader.read(buf)) != -1 && sb.length() < maxChars) {
                int remaining = maxChars - sb.length();
                sb.append(buf, 0, Math.min(read, remaining));
            }
            return sb.toString().trim();
        } catch (IOException ignored) {
            return "";
        } catch (RuntimeException ignored) {
            return "";
        } finally {
            if (reader != null) {
                try { reader.close(); } catch (IOException ignored) {}
            } else if (in != null) {
                try { in.close(); } catch (IOException ignored) {}
            }
        }
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        if (bytes < 1024L * 1024L) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public static String formatTypeBadge(FileEntry entry) {
        if (entry == null) return "FILE";
        String name = entry.displayName;
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < name.length()) {
            String ext = name.substring(dot + 1).toUpperCase(Locale.ROOT);
            if (ext.length() <= 5) return ext;
        }
        String mime = entry.mimeType.toLowerCase(Locale.ROOT);
        if (mime.contains("pdf")) return "PDF";
        if (mime.startsWith("image/")) return "IMG";
        if (mime.startsWith("text/")) return "TXT";
        if (mime.startsWith("audio/")) return "AUDIO";
        if (mime.startsWith("video/")) return "VIDEO";
        return "FILE";
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
