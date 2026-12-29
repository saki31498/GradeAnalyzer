import java.nio.file.*;
import java.util.*;

public class GradeTest {
    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        GradeAnalyzer.Book b = GradeAnalyzer.read(Paths.get(GradeAnalyzer.SAMPLE));
        check(b.rows.size()==240 && b.students.size()==60 && b.groups.size()==12);
        int[][] expected = {{14,20,13,13,0},{10,12,17,10,11},{4,5,10,12,29},{4,4,11,18,23}};
        int index=0;
        for (String subject:GradeAnalyzer.SUBJECTS) {
            List<GradeAnalyzer.Grade> list=b.bySubject.get(subject);
            check(list.size()==60 && Arrays.equals(GradeAnalyzer.counts(list),expected[index++]));
        }
        check(GradeAnalyzer.personal(b.byId.get("1")).contains(GradeAnalyzer.mean(b.byId.get("1")).toString()));
        String rank=GradeAnalyzer.ranking(b);
        check(rank.contains("88.25") && rank.contains("80.50") && !rank.contains("78.75"));
        check(rank.lines().filter(line->line.trim().startsWith("2 ")).count()==2);
        Path file=Files.createTempFile("gradebook",".csv");
        try {
            String row="1,小明,2,0,59,60,100";
            Files.writeString(file,"\uFEFF"+GradeAnalyzer.HEADER+"\n"+row);
            check(Arrays.equals(GradeAnalyzer.counts(GradeAnalyzer.read(file).rows),new int[]{1,0,0,1,2}));
            for (String bad:new String[]{"",row+"\n"+row,"1,A,1,0,50,60,101","1,A,1,5,5,5","1,A,1,5,,5,6","1,A,0,1,2,3,4"}) {
                Files.writeString(file,GradeAnalyzer.HEADER+"\n"+bad);
                try { GradeAnalyzer.read(file); throw new AssertionError(); }
                catch(java.io.IOException expectedError) { check(expectedError.getMessage()!=null); }
            }
        } finally { Files.deleteIfExists(file); }
        System.out.println("All tests passed.");
    }
}
