package com.saas.crm.service.reporte;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.saas.crm.dto.reporte.asistente.ReporteConsultaParametros;
import com.saas.crm.dto.reporte.asistente.ReporteRespuestaDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Servicio encargado de generar archivos exportables en formatos PDF y XLSX (Excel)
 * utilizando OpenPDF y Apache POI, repitiendo la query fija en el servidor.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReporteExportService {

    private final ReporteQueryService reporteQueryService;

    /**
     * Reejecuta la query de forma segura en el servidor y genera el archivo binario solicitado.
     *
     * @param parametros parámetros estructurados del reporte
     * @param formato    "pdf" o "xlsx"
     * @return arreglo de bytes del archivo generado
     */
    public byte[] exportarReporte(ReporteConsultaParametros parametros, String formato) {
        if (parametros == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los parámetros de consulta son obligatorios.");
        }

        // Repetir la query fija en el servidor (validando tenant y rol)
        ReporteRespuestaDTO reporte = reporteQueryService.ejecutarReporte(parametros);

        String fmt = formato != null ? formato.toLowerCase().trim() : "xlsx";
        return switch (fmt) {
            case "xlsx", "excel" -> generarExcel(reporte);
            case "pdf" -> generarPdf(reporte);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Formato de exportación no soportado: " + formato + ". Utilice 'pdf' o 'xlsx'.");
        };
    }

    /**
     * Genera un libro de Excel (.xlsx) con Apache POI.
     */
    private byte[] generarExcel(ReporteRespuestaDTO reporte) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Reporte Analítico");
            sheet.setDisplayGridlines(true);

            // 1. Estilos y Fuentes
            XSSFFont titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleFont.setColor(new XSSFColor(new Color(15, 23, 42), null)); // slate-900

            XSSFCellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);

            XSSFFont subtitleFont = workbook.createFont();
            subtitleFont.setItalic(true);
            subtitleFont.setFontHeightInPoints((short) 9);
            subtitleFont.setColor(new XSSFColor(new Color(100, 116, 139), null)); // slate-500

            XSSFCellStyle subtitleStyle = workbook.createCellStyle();
            subtitleStyle.setFont(subtitleFont);

            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(new XSSFColor(Color.WHITE, null));
            headerFont.setFontHeightInPoints((short) 10);

            XSSFCellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(new Color(37, 99, 235), null)); // blue-600
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            establecerBordes(headerStyle);

            XSSFFont dataFont = workbook.createFont();
            dataFont.setFontHeightInPoints((short) 9);

            XSSFCellStyle dataStylePar = workbook.createCellStyle();
            dataStylePar.setFont(dataFont);
            dataStylePar.setVerticalAlignment(VerticalAlignment.CENTER);
            establecerBordes(dataStylePar);

            XSSFCellStyle dataStyleImpar = workbook.createCellStyle();
            dataStyleImpar.setFont(dataFont);
            dataStyleImpar.setFillForegroundColor(new XSSFColor(new Color(248, 250, 252), null)); // slate-50
            dataStyleImpar.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            dataStyleImpar.setVerticalAlignment(VerticalAlignment.CENTER);
            establecerBordes(dataStyleImpar);

            // 2. Fila de Título
            int rowIdx = 0;
            Row titleRow = sheet.createRow(rowIdx++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(reporte.titulo());
            titleCell.setCellStyle(titleStyle);

            // 3. Fila de Subtítulo con fecha
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            Row subtitleRow = sheet.createRow(rowIdx++);
            Cell subCell = subtitleRow.createCell(0);
            subCell.setCellValue("Generado el: " + timestamp + " | SaaS CRM & eCommerce");
            subCell.setCellStyle(subtitleStyle);

            // 3.1 Análisis y Conclusiones Ejecutivas
            String conclusion = reporte.conclusion() != null ? reporte.conclusion()
                    : (reporte.parametros() != null ? reporte.parametros().conclusion() : null);
            if (conclusion != null && !conclusion.isBlank()) {
                Row conclRow = sheet.createRow(rowIdx++);
                Cell cCell = conclRow.createCell(0);
                cCell.setCellValue("Análisis Ejecutivo: " + conclusion);
                cCell.setCellStyle(subtitleStyle);
            }

            rowIdx++; // Fila vacía de separación

            // 4. Cabecera de la tabla
            Row headerRow = sheet.createRow(rowIdx++);
            headerRow.setHeightInPoints(24);
            List<String> columnas = reporte.columnas();
            for (int col = 0; col < columnas.size(); col++) {
                Cell c = headerRow.createCell(col);
                c.setCellValue(columnas.get(col));
                c.setCellStyle(headerStyle);
            }

            // 5. Filas de datos
            List<List<String>> filas = reporte.filas();
            for (int r = 0; r < filas.size(); r++) {
                Row dataRow = sheet.createRow(rowIdx++);
                dataRow.setHeightInPoints(20);
                List<String> fila = filas.get(r);
                XSSFCellStyle rowStyle = (r % 2 == 0) ? dataStylePar : dataStyleImpar;

                for (int col = 0; col < fila.size(); col++) {
                    Cell c = dataRow.createCell(col);
                    c.setCellValue(fila.get(col));
                    c.setCellStyle(rowStyle);
                }
            }

            // 6. Ancho de columnas calculado de forma segura (sin depender de java.awt FontMetrics en entornos headless)
            for (int col = 0; col < columnas.size(); col++) {
                int maxLen = columnas.get(col).length();
                for (List<String> fila : filas) {
                    if (col < fila.size() && fila.get(col) != null) {
                        maxLen = Math.max(maxLen, fila.get(col).length());
                    }
                }
                int calculatedWidth = Math.min(Math.max((maxLen + 4) * 256, 4000), 15000);
                sheet.setColumnWidth(col, calculatedWidth);
            }

            workbook.write(out);
            return out.toByteArray();

        } catch (Exception e) {
            log.error("Error al exportar reporte a Excel (XLSX)", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error al generar archivo Excel: " + e.getMessage());
        }
    }

    /**
     * Genera un documento PDF con OpenPDF.
     */
    private byte[] generarPdf(ReporteRespuestaDTO reporte) {
        Document document = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfWriter.getInstance(document, out);
            document.open();

            // 1. Fuentes
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 23, 42));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(100, 116, 139));
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, new Color(30, 41, 59));

            // 2. Encabezado del documento
            Paragraph pTitulo = new Paragraph(reporte.titulo(), titleFont);
            pTitulo.setSpacingAfter(3);
            document.add(pTitulo);

            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            Paragraph pSub = new Paragraph("Generado el: " + timestamp + " | SaaS CRM & eCommerce", subFont);
            pSub.setSpacingAfter(10);
            document.add(pSub);

            // 2.1 Sección de Análisis y Conclusiones Ejecutivas
            String conclusionPdf = reporte.conclusion() != null ? reporte.conclusion()
                    : (reporte.parametros() != null ? reporte.parametros().conclusion() : null);

            if (conclusionPdf != null && !conclusionPdf.isBlank()) {
                PdfPTable calloutTable = new PdfPTable(1);
                calloutTable.setWidthPercentage(100);
                calloutTable.setSpacingBefore(2);
                calloutTable.setSpacingAfter(12);

                Font calloutTitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, new Color(30, 58, 138)); // Blue-900
                Font calloutBodyFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, new Color(51, 65, 85)); // Slate-700

                Paragraph calloutContent = new Paragraph();
                calloutContent.add(new Phrase("ANÁLISIS Y CONCLUSIONES EJECUTIVAS\n", calloutTitleFont));
                calloutContent.add(new Phrase(conclusionPdf, calloutBodyFont));

                PdfPCell calloutCell = new PdfPCell(calloutContent);
                calloutCell.setBackgroundColor(new Color(239, 246, 255)); // Blue-50
                calloutCell.setBorderColor(new Color(191, 219, 254)); // Blue-200
                calloutCell.setBorderWidth(1.2f);
                calloutCell.setPadding(8);
                calloutTable.addCell(calloutCell);

                document.add(calloutTable);
            }

            // 3. Tabla de datos
            List<String> columnas = reporte.columnas();
            PdfPTable table = new PdfPTable(columnas.size());
            table.setWidthPercentage(100);
            table.setSpacingBefore(5);

            Color headerBg = new Color(37, 99, 235); // Blue-600
            for (String colName : columnas) {
                PdfPCell cell = new PdfPCell(new Phrase(colName, headerFont));
                cell.setBackgroundColor(headerBg);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                cell.setPadding(7);
                cell.setBorderColor(new Color(203, 213, 225));
                table.addCell(cell);
            }

            Color zebraBg = new Color(248, 250, 252);
            List<List<String>> filas = reporte.filas();
            for (int r = 0; r < filas.size(); r++) {
                List<String> fila = filas.get(r);
                Color rowBg = (r % 2 == 0) ? Color.WHITE : zebraBg;

                for (String val : fila) {
                    PdfPCell cell = new PdfPCell(new Phrase(val != null ? val : "—", cellFont));
                    cell.setBackgroundColor(rowBg);
                    cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                    cell.setPadding(6);
                    cell.setBorderColor(new Color(226, 232, 240));
                    table.addCell(cell);
                }
            }

            document.add(table);
            document.close();

            return out.toByteArray();

        } catch (Exception e) {
            log.error("Error al exportar reporte a PDF", e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Error al generar archivo PDF: " + e.getMessage());
        }
    }

    private void establecerBordes(XSSFCellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        XSSFColor borderColor = new XSSFColor(new Color(226, 232, 240), null);
        style.setTopBorderColor(borderColor);
        style.setBottomBorderColor(borderColor);
        style.setLeftBorderColor(borderColor);
        style.setRightBorderColor(borderColor);
    }
}
