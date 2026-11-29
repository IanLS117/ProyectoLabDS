package ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import mx.desarrollo.facade.FacadeReportes.Reporte;
import mx.desarrollo.facade.FacadeReportes.Tecnico;

final class ReporteExcel {
    private static final String HOJA = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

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
                    </Relationships>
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
            xml.writeStartElement("sheetData");
            fila(xml, "Reporte de tickets SIGETI");
            fila(xml, "Fecha de registro desde", reporte.desde(), "Fecha de registro hasta", reporte.hasta());
            fila(xml, "Estado", reporte.estado(), "Prioridad", reporte.prioridad(), "RFC técnico", reporte.rfcTecnico());
            fila(xml, "Registrados", reporte.resumen().total(), "Atendidos", reporte.resumen().enAtencion() + reporte.resumen().terminados(),
                    "Pendientes de iniciar", reporte.resumen().enviados());
            fila(xml);
            fila(xml, "Estado", "Tickets");
            for (var estado : reporte.estados()) {
                fila(xml, estado.nombre(), estado.total());
            }
            fila(xml);
            fila(xml, "Categoría", "Tickets");
            for (var categoria : reporte.categorias()) {
                fila(xml, categoria.nombre(), categoria.total());
            }
            fila(xml);
            fila(xml, "Técnico", "RFC", "Registrados", "Enviados", "En atención", "Terminados", "Otros", "Activos",
                    "Atención (min)", "Resolución (min)", "Resolución (%)");
            for (Tecnico tecnico : reporte.tecnicos()) {
                fila(xml, tecnico.nombre(), tecnico.rfc(), tecnico.total(), tecnico.enviados(), tecnico.enAtencion(),
                        tecnico.terminados(), tecnico.otros(), tecnico.activos(),
                        tecnico.promedioAtencionMin(), tecnico.promedioResolucionMin(), tecnico.porcentajeResolucion());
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
        xml.writeStartElement("row");
        for (Object valor : valores) {
            xml.writeStartElement("c");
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

    private static void agregar(ZipOutputStream zip, String nombre, String texto) throws IOException {
        zip.putNextEntry(new ZipEntry(nombre));
        zip.write(texto.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
