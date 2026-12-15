import java.io.*;
import java.util.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import technology.tabula.*;
import technology.tabula.extractors.*;
public class NominationSummary {
 static String rowText(java.util.List<RectangularTextContainer> row) { StringBuilder b=new StringBuilder(); for(RectangularTextContainer c:row) if(c!=null&&c.getText()!=null&&!c.getText().isBlank()) b.append(" | ").append(c.getText().replace('\r',' ').replace('\n',' ')); return b.toString(); }
 public static void main(String[] a) throws Exception {
  File dir=new File(a[0]); File[] files=dir.listFiles((d,n)->n.toLowerCase().endsWith(".pdf")); Arrays.sort(files,Comparator.comparing(File::getName));
  for(File f:files) { System.out.println("\n===== "+f.getName()+" ====="); try(PDDocument d=PDDocument.load(f)) {
   for(int p=1;p<=d.getNumberOfPages();p++) {
    Page page=new ObjectExtractor(d).extract(p); int ti=0;
    for(Table t:new SpreadsheetExtractionAlgorithm().extract(page)) {
     List<List<RectangularTextContainer>> rows=t.getRows(); boolean relevant=false;
     for(List<RectangularTextContainer> row:rows) { String s=rowText(row).toLowerCase(); if(s.contains("ucc")||s.contains("nominee 1")||s.contains("nominee 2")||s.contains("nominee 3")||s.contains("date")) relevant=true; }
     if(relevant) { System.out.println("PAGE "+p+" TABLE "+ti+" rows="+rows.size()); int ri=0; for(List<RectangularTextContainer> row:rows) System.out.println(" row"+(ri++)+rowText(row)); }
     ti++;
    }
   }
  } catch(Exception e){System.out.println("ERROR "+e);}}
 }
}
