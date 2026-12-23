package com.tableflow;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.rendering.PDFRenderer;
import static org.junit.jupiter.api.Assertions.*;
class DailyReportPdfTest{
 @Test void rendersCompleteMultipageReport()throws Exception{
  var orders=new ArrayList<Map<String,Object>>();
  for(int id=1;id<=70;id++)orders.add(Map.of("id",id,"table_label","Table 01","branch","Main","source","CUSTOMER","status","Served","total",15000,"created",1700000000,"items",List.of(Map.of("qty",1,"name","Paneer Tikka "+id+" - "+("Long menu description ".repeat(12)),"price",15000,"note","Less spicy"))));
  var summary=new HashMap<String,Object>();for(String k:List.of("collected","payment_count","cash","upi","card","orders","main_orders","suborders","cancelled","order_value","cancelled_value","invoice_count","billed","tax","outstanding","unbilled_value"))summary.put(k,0);
  var report=Map.<String,Object>of("date","2026-12-23","generated_at",1700000000,"restaurant",Map.of("seller_name","Test Restaurant","gstin",""),"summary",summary,"orders",orders,"invoices",List.of(),"payments",List.of());
  try(var pdf=Loader.loadPDF(DailyReportPdf.render(report))){assertTrue(pdf.getNumberOfPages()>2);String text=new PDFTextStripper().getText(pdf);assertTrue(text.contains("Paneer Tikka 1"));assertTrue(text.contains("Paneer Tikka 70"));assertTrue(text.contains("Payment transaction history"));var img=new PDFRenderer(pdf).renderImageWithDPI(0,96);assertTrue(img.getWidth()>1000&&img.getHeight()>700);assertTrue(pdf.getPage(0).getMediaBox().getWidth()>pdf.getPage(0).getMediaBox().getHeight());assertTrue(text.contains("Item-level details"));assertTrue(text.contains("Parent ID"));assertTrue(text.contains("Order history (continued)"));assertTrue(text.contains("Line total"));}
 }
}
