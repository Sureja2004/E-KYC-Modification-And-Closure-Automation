import java.io.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import technology.tabula.*;
import technology.tabula.extractors.*;
public class InspectNuvama {
 public static void main(String[] a) throws Exception {
  try (PDDocument d=PDDocument.load(new File(a[0]))) {
   for (int p=1;p<=d.getNumberOfPages();p++) {
    Page page=new ObjectExtractor(d).extract(p);
    System.out.println("PAGE "+p);
    int ti=0;
    for (Table t:new SpreadsheetExtractionAlgorithm().extract(page)) {
     System.out.println("TABLE "+ti++ + " rows="+t.getRows().size());
     int ri=0; for (java.util.List<RectangularTextContainer> row:t.getRows()) {
      System.out.print("  row"+ri+++": ");
      for (RectangularTextContainer c:row) System.out.print("["+c.getText().replace("\n","|")+"],");
      System.out.println();
     }
    }
   }
  }
 }
}
