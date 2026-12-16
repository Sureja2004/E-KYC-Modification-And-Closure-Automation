import java.nio.file.Files;
import java.nio.file.Path;
import com.secmark.scrapper.api.service.TemplateFinder;
import com.secmark.scrapper.api.vo.TemplateVO;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.itextpdf.kernel.pdf.canvas.parser.listener.SimpleTextExtractionStrategy;
public class TemplateInspect {
 public static void main(String[] args) throws Exception {
  byte[] bytes=Files.readAllBytes(Path.of(args[0]));
  TemplateVO t=new TemplateFinder().findTemplate(bytes);
  System.out.println("TEMPLATE="+(t==null?"<none>":t.getTemplateName()));
  try(PdfDocument pdf=new PdfDocument(new PdfReader(args[0]))) {
   for(int i=1;i<=pdf.getNumberOfPages();i++) {
    String text=PdfTextExtractor.getTextFromPage(pdf.getPage(i),new SimpleTextExtractionStrategy());
    System.out.println("PAGE="+i+" TEXTLEN="+text.length()+" CONTAINS_FORM_TITLE="+text.toLowerCase().contains("account details addition/modification request form"));
    if(i<=2) System.out.println(text.substring(0,Math.min(text.length(),700)).replace('\n',' '));
   }
  }
 }
}
