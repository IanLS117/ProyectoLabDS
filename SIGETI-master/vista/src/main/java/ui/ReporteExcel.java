package ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import mx.desarrollo.facade.FacadeReportes.Reporte;
import mx.desarrollo.facade.FacadeReportes.Tecnico;

final class ReporteExcel {
    private static final String HOJA = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final LocalDate EPOCA_EXCEL = LocalDate.of(1899, 12, 30);
    private static final int[] ANCHOS = {36, 23, 17, 16, 24, 17, 12, 12, 19, 20, 18};

    private enum Estilo {
        POR_DEFECTO(0), TITULO(1), ENCABEZADO(2), FECHA_HORA(3), PORCENTAJE(4), MINUTOS(5);

        private final int indice;

        Estilo(int indice) {
            this.indice = indice;
        }
    }

    private record Celda(Object valor, Estilo estilo) {}

    private ReporteExcel() {}

    static byte[] generar(Reporte reporte) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            agregar(zip, "[Content_Types].xml", """
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                      <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    </Types>
                    """);
            agregar(zip, "_rels/.rels", """
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """);
            agregar(zip, "xl/workbook.xml", """
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="Reporte SIGETI" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>
                    """);
            agregar(zip, "xl/_rels/workbook.xml.rels", """
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                    </Relationships>
                    """);
            agregar(zip, "xl/styles.xml", """
                    <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <numFmts count="3">
                        <numFmt numFmtId="164" formatCode="dd/mm/yyyy hh:mm"/>
                        <numFmt numFmtId="165" formatCode="[=1]0&quot; &quot;%;[=0]0&quot; &quot;%;0.0&quot; &quot;%"/>
                        <numFmt numFmtId="166" formatCode="0.0"/>
                      </numFmts>
                      <fonts count="3">
                        <font><sz val="11"/><name val="Calibri"/></font>
                        <font><b/><sz val="17"/><color rgb="FF7B1441"/><name val="Calibri"/></font>
                        <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
                      </fonts>
                      <fills count="3">
                        <fill><patternFill patternType="none"/></fill>
                        <fill><patternFill patternType="gray125"/></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FF7B1441"/><bgColor indexed="64"/></patternFill></fill>
                      </fills>
                      <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
                      <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                      <cellXfs count="6">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                        <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                        <xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
                        <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                        <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                        <xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                      </cellXfs>
                      <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
                    </styleSheet>
                    """);
            escribirHoja(zip, reporte);
        }
        return bytes.toByteArray();
    }

    private static void escribirHoja(ZipOutputStream zip, Reporte reporte) throws IOException {
        zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
        try {
            XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(zip, "UTF-8");
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeStartElement("worksheet");
            xml.writeDefaultNamespace(HOJA);
            xml.writeStartElement("cols");
            for (int i = 0; i < ANCHOS.length; i++) {
                xml.writeEmptyElement("col");
                String columna = Integer.toString(i + 1);
                xml.writeAttribute("min", columna);
                xml.writeAttribute("max", columna);
                xml.writeAttribute("width", Integer.toString(ANCHOS[i]));
                xml.writeAttribute("customWidth", "1");
            }
            xml.writeEndElement();
            xml.writeStartElement("sheetData");
            fila(xml, Estilo.TITULO, "Reporte de tickets SIGETI");
            fila(xml, "Fecha de generación",
                    new Celda(fechaExcel(reporte.generadoEn()), Estilo.FECHA_HORA));
            fila(xml, "Período de registro", reporte.periodoRegistro());
            fila(xml, "Estado", reporte.estado() == null ? "Todos" : reporte.estado(),
                    "Prioridad", reporte.prioridad() == null ? "Todas" : reporte.prioridad(),
                    "RFC técnico", reporte.rfcTecnico() == null ? "Todos" : reporte.rfcTecnico());
            fila(xml);
            fila(xml, Estilo.ENCABEZADO, "Registrados", "Atendidos", "Pendientes de iniciar");
            fila(xml, reporte.resumen().total(), reporte.resumen().enAtencion() + reporte.resumen().terminados(),
                    reporte.resumen().enviados());
            fila(xml);
            fila(xml, Estilo.ENCABEZADO, "Estado", "Tickets");
            for (var estado : reporte.estados()) {
                fila(xml, estado.nombre(), estado.total());
            }
            fila(xml);
            fila(xml, Estilo.ENCABEZADO, "Categoría", "Tickets");
            for (var categoria : reporte.categorias()) {
                fila(xml, categoria.nombre(), categoria.total());
            }
            fila(xml);
            fila(xml, Estilo.ENCABEZADO, "Técnico", "RFC", "Registrados", "Enviados", "En atención", "Terminados", "Otros", "Activos",
                    "Atención (min)", "Resolución (min)", "Resolución (%)");
            for (Tecnico tecnico : reporte.tecnicos()) {
                fila(xml, tecnico.nombre(), tecnico.rfc(), tecnico.total(), tecnico.enviados(), tecnico.enAtencion(),
                        tecnico.terminados(), tecnico.otros(), tecnico.activos(),
                        promedio(tecnico.promedioAtencionMin()), promedio(tecnico.promedioResolucionMin()),
                        new Celda(tecnico.porcentajeResolucion() / 100.0, Estilo.PORCENTAJE));
            }
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.flush();
        } catch (XMLStreamException error) {
            throw new IOException("No se pudo escribir la hoja de Excel.", error);
        }
        zip.closeEntry();
    }

    private static void fila(XMLStreamWriter xml, Object... valores) throws XMLStreamException {
        fila(xml, Estilo.POR_DEFECTO, valores);
    }

    private static void fila(XMLStreamWriter xml, Estilo estiloFila, Object... valores) throws XMLStreamException {
        xml.writeStartElement("row");
        for (Object entrada : valores) {
            Celda celda = entrada instanceof Celda conEstilo ? conEstilo : new Celda(entrada, estiloFila);
            Object valor = celda.valor();
            xml.writeStartElement("c");
            if (celda.estilo() != Estilo.POR_DEFECTO) {
                xml.writeAttribute("s", Integer.toString(celda.estilo().indice));
            }
            if (valor instanceof Number) {
                xml.writeStartElement("v");
                xml.writeCharacters(valor.toString());
                xml.writeEndElement();
            } else {
                xml.writeAttribute("t", "inlineStr");
                xml.writeStartElement("is");
                xml.writeStartElement("t");
                xml.writeCharacters(valor == null ? "" : valor.toString());
                xml.writeEndElement();
                xml.writeEndElement();
            }
            xml.writeEndElement();
        }
        xml.writeEndElement();
    }

    private static Object promedio(Double minutos) {
        return minutos == null ? "Sin datos" : new Celda(minutos, Estilo.MINUTOS);
    }

    private static double fechaExcel(LocalDateTime fecha) {
        return ChronoUnit.DAYS.between(EPOCA_EXCEL, fecha.toLocalDate())
                + fecha.toLocalTime().toSecondOfDay() / 86400.0;
    }

    private static void agregar(ZipOutputStream zip, String nombre, String texto) throws IOException {
        zip.putNextEntry(new ZipEntry(nombre));
        zip.write(texto.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
