# 學生成績資料分析系統｜第 2 組

解壓縮後以 NetBeans 的 File → Open Project 選取含有 build.xml 的 GradeAnalyzer 資料夾，按 Run。使用 JDK 11 以上，建議 JDK 21。在 Output 視窗輸入數字，每一步按 Enter 確認。

1. 選 1，路徑留白按 Enter 讀取 data/gradebook.csv，顯示 60 人、12 組、4 科、240 筆。再按 Enter 回主選單。
2. 選 2，輸入科目編號或名稱。1 國文、2 英文、3 數學、4 自然。
3. 選 3 → 3 看數學分布。
4. 選 4 看四科等權平均前五名。同分者並列並按座號排序，下一名跳號。
5. 選 5 輸入座號，例如 1，可查詢組別、姓名、四科與平均。
6. 選 6 逐筆取出最近查詢，選 0 離開。

可用 ant test 測試、ant run 執行、ant jar 打包。一般終端機也能在根目錄執行以下兩行。

```
javac -encoding UTF-8 -d build/classes src/GradeAnalyzer.java
java -cp build/classes GradeAnalyzer
```

CSV 採 UTF-8，第一列為「座號,姓名,組別,國文,英文,數學,自然」。座號和組別為不加前導零的正整數，座號不可重複。分數為 0 至 100 的整數，60 分及格。欄位內不可含逗號、雙引號或換行。匯入失敗時原資料不變。

公開範例採用代稱並重新安排座號與組別。請勿提交含真實個資的成績表。
