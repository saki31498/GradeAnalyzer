import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** 第 2 組：以終端機操作的成績分析工具。每列代表一名學生的一科成績。 */
public class GradeAnalyzer {
    static final String SAMPLE = "data/gradebook.csv";
    static final int PASS = 60;
    static final String[] SUBJECTS = {"國文","英文","數學","自然"};
    static final String HEADER = "座號,姓名,組別,國文,英文,數學,自然";
    static class Grade {
        final String id, name, subject, group;
        final int score;
        Grade(String[] fields, int index) {
            id = fields[0];
            name = fields[1];
            group = fields[2];
            subject = SUBJECTS[index];
            score = Integer.parseInt(fields[index+3]);
        }
    }

    // 清單保存原始紀錄。兩個字典共用同一筆 Grade，查詢時不必再讀檔。
    static class Book {
        final List<Grade> rows = new ArrayList<>();
        final Map<String,List<Grade>> bySubject = new LinkedHashMap<>();
        final Map<String,List<Grade>> byId = new LinkedHashMap<>();
        final Set<String> groups = new HashSet<>();
        final Set<String> students = new LinkedHashSet<>();

        void add(Grade g) {
            List<Grade> personal = byId.computeIfAbsent(g.id, k -> new ArrayList<>());
            for (Grade old : personal) {
                if (!old.name.equals(g.name)) throw new IllegalArgumentException("同一座號有不同姓名");
                if (old.subject.equals(g.subject)) throw new IllegalArgumentException("座號與科目重複");
            }
            students.add(g.id);
            groups.add(g.group);
            rows.add(g);
            personal.add(g);
            bySubject.computeIfAbsent(g.subject, k -> new ArrayList<>()).add(g);
        }
    }

    /** 先驗證整份檔案，全部成功才交給主程式取代原資料。 */
    static Book read(Path path) throws IOException {
        Book next = new Book();
        Queue<String> pending = new ArrayDeque<>();
        try (BufferedReader file = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String header = file.readLine();
            if (header == null || !header.replace("\uFEFF","").trim().equals(HEADER))
                throw new IOException("標題須為 " + HEADER);
            String line;
            while ((line = file.readLine()) != null) pending.offer(line);
        }
        // 佇列先進先出，包含空白列，錯誤行號才能對回原檔。
        int lineNo = 1;
        while (!pending.isEmpty()) {
            lineNo++;
            String line = pending.remove();
            if (line.trim().isEmpty()) continue;
            try {
                String[] fields = line.split(",", -1);
                if (fields.length != 7) throw new IllegalArgumentException("應有七欄");
                for (int i=0; i<fields.length; i++) {
                    fields[i] = fields[i].trim();
                    if (fields[i].isEmpty() || fields[i].contains("\""))
                        throw new IllegalArgumentException("欄位不可空白或含引號");
                }
                if (!fields[0].matches("[1-9][0-9]{0,8}") || !fields[2].matches("[1-9][0-9]{0,8}"))
                    throw new IllegalArgumentException("座號和組別請填正整數，不加前導零");
                if (next.students.contains(fields[0]))
                    throw new IllegalArgumentException("座號重複：" + fields[0]);
                // 原檔一列是一位學生，從第 4 欄開始拆成四筆，讓各科可分別統計。
                for (int i=0; i<SUBJECTS.length; i++) {
                    String value = fields[i+3];
                    if (!value.matches("[0-9]{1,3}") || Integer.parseInt(value)>100)
                        throw new IllegalArgumentException(SUBJECTS[i]+"成績限 0 到 100 的整數");
                    next.add(new Grade(fields, i));
                }
            } catch (IllegalArgumentException ex) {
                throw new IOException("第 " + lineNo + " 行：" + ex.getMessage());
            }
        }
        if (next.rows.isEmpty()) throw new IOException("找不到成績紀錄");
        return next;
    }

    static IntSummaryStatistics stats(List<Grade> rows) {
        return rows.stream().mapToInt(g -> g.score).summaryStatistics();
    }

    // 分組由高到低，100 分與 90 分在同一組。
    static int[] counts(List<Grade> rows) {
        int[] bins = new int[5];
        for (Grade g : rows) bins[g.score >= 90 ? 0 : g.score < PASS ? 4 : 9 - g.score/10]++;
        return bins;
    }

    static String subjectReport(List<Grade> rows, boolean details) {
        StringBuilder out = new StringBuilder(details ? "【科目統計】" : "【成績分布】");
        out.append(rows.get(0).subject).append("    修課人數 ").append(rows.size()).append(" 人\n");
        if (details) {
            IntSummaryStatistics s = stats(rows);
            long passed = rows.stream().filter(g -> g.score >= PASS).count();
            out.append(String.format(Locale.ROOT,"平均 %.2f 分    最高 %d 分    最低 %d 分\n",
                    s.getAverage(), s.getMax(), s.getMin()));
            out.append("及格 ").append(passed).append(" 人    未及格 ").append(rows.size()-passed).append(" 人\n");
        }
        String[] labels = {"90-100","80-89 ","70-79 ","60-69 "," 0-59 "};
        int[] bins = counts(rows);
        int unit = (Arrays.stream(bins).max().getAsInt()+29)/30;
        out.append("\n每個 # 代表 ").append(unit).append(" 人").append(unit>1 ? "（不足一格進位）\n" : "\n");
        for (int i=0; i<bins.length; i++)
            out.append(String.format("%s  %3d 人  %s\n",labels[i],bins[i],"#".repeat((bins[i]+unit-1)/unit)));
        return out.toString();
    }

    // 先將實際修課平均四捨五入到兩位，再依顯示分數排名。
    static BigDecimal mean(List<Grade> rows) {
        return BigDecimal.valueOf(stats(rows).getSum()).divide(BigDecimal.valueOf(rows.size()),2,RoundingMode.HALF_UP);
    }

    static String ranking(Book b) {
        Map<String, BigDecimal> averages = new HashMap<>();
        for (String id : b.students) averages.put(id, mean(b.byId.get(id)));
        List<String> ids = new ArrayList<>(b.students);
        ids.sort(Comparator.comparing((String id) -> averages.get(id)).reversed().thenComparingInt(Integer::parseInt));
        StringBuilder out = new StringBuilder("【排行榜】全班總平均前 5 名（同分並列）\n名次   座號   組別   姓名      總平均\n");
        int rank = 0;
        BigDecimal previous = null;
        for (int i=0; i<ids.size(); i++) {
            String id = ids.get(i);
            BigDecimal avg = averages.get(id);
            // 例如 1、2、2、4；第五名若多人同分則全部列出。
            if (!avg.equals(previous)) rank = i+1;
            if (rank > 5) break;
            previous = avg;
            out.append(String.format(" %2d    %3s    %3s    %s    %6s\n",rank,id,b.byId.get(id).get(0).group,b.byId.get(id).get(0).name,avg));
        }
        return out.toString();
    }

    static String personal(List<Grade> rows) {
        Grade first = rows.get(0);
        StringBuilder out = new StringBuilder("【個人成績】座號 "+first.id+"  第 "+first.group+" 組  "+first.name+"\n");
        for (Grade g : rows) out.append(g.subject+"    "+g.score+" 分"+(g.score<PASS?"  未及格":"")+"\n");
        return out.append("總平均      "+mean(rows)+" 分\n").toString();
    }

    final Scanner input = new Scanner(System.in);
    Book book = new Book();
    // 堆疊後進先出。新資料匯入後清空歷程，以免顯示舊的結果。
    final Deque<String> history = new ArrayDeque<>();

    String ask(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        if (!input.hasNextLine()) throw new NoSuchElementException();
        return input.nextLine().trim();
    }

    void load() {
        String path = ask("CSV 路徑（直接按 Enter 載入範例）：").replace("\"","");
        try {
            book = read(Paths.get(path.isEmpty() ? SAMPLE : path));
            history.clear();
            System.out.printf("匯入成功：%d 位學生、%d 組、%d 科、%d 筆成績。%n",
                    book.students.size(),book.groups.size(),book.bySubject.size(),book.rows.size());
        } catch (IOException | InvalidPathException ex) {
            System.out.println("匯入失敗，資料未變更。請檢查路徑及 UTF-8 格式。");
            System.out.println(ex.getMessage());
        }
    }

    void query(String choice) {
        if (book.rows.isEmpty()) { System.out.println("請先選 1 匯入成績資料。"); return; }
        String report;
        switch (choice) {
            case "2": case "3":
                List<String> names = new ArrayList<>(book.bySubject.keySet());
                for (int i=0; i<names.size(); i++) System.out.print((i+1)+". "+names.get(i)+"   ");
                String key = ask("\n請輸入科目名稱或編號：");
                if (!book.bySubject.containsKey(key))
                    for (int i=0; i<names.size(); i++) if (key.equals(""+(i+1))) key = names.get(i);
                if (!book.bySubject.containsKey(key)) { System.out.println("查無此科目。"); return; }
                report = subjectReport(book.bySubject.get(key),choice.equals("2"));
                break;
            case "4": report = ranking(book); break;
            case "5":
                String id = ask("請輸入座號（例如 "+book.students.iterator().next()+"）：");
                if (!book.students.contains(id)) { System.out.println("查無此座號。"); return; }
                report = personal(book.byId.get(id));
                break;
            default:
                System.out.print(history.isEmpty() ? "目前沒有查詢紀錄。\n" : history.pop());
                return;
        }
        history.push(report);
        System.out.print(report);
    }

    void run() {
        while (true) {
            System.out.println("\n========== 學生成績資料分析系統 ==========");
            System.out.println(book.rows.isEmpty() ? "尚未載入資料，請先選 1。" :
                    "已載入 "+book.students.size()+" 位學生、"+book.bySubject.size()+" 科");
            System.out.println(" 1. 匯入成績資料 (CSV)\n 2. 科目統計\n 3. 成績分布\n 4. 排行榜查詢\n 5. 學生個人成績查詢\n 6. 回看最近查詢（逐筆取出）\n 0. 結束程式");
            String choice = ask("請輸入功能編號：");
            if (choice.equals("0")) { System.out.println("程式已結束。"); return; }
            if (choice.equals("1")) load();
            else if (choice.matches("[2-6]")) query(choice);
            else System.out.println("請輸入 0 到 6 的功能編號。");
            ask("按 Enter 返回主選單...");
        }
    }

    public static void main(String[] args) {
        // IDE 或管線可能沿用 Windows 的 MS950，統一使用 UTF-8 輸出。
        if (System.console() == null)
            System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        try { new GradeAnalyzer().run(); }
        catch (NoSuchElementException end) { System.out.println("\n輸入已結束。"); }
    }
}
