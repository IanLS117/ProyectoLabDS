package ui;

import helper.SesionActual;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import java.io.IOException;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import mx.desarrollo.delegate.DelegateReportes;
import mx.desarrollo.delegate.DelegateUsuario;
import mx.desarrollo.facade.FacadeReportes;
import mx.desarrollo.facade.FacadeReportes.Reporte;

@Named("reportesUI")
@ViewScoped
public class ReportesBeanUI implements Serializable {
    private static final Logger LOG = Logger.getLogger(ReportesBeanUI.class.getName());

    public record OpcionTecnico(String rfc, String nombre) implements Serializable {}

    private List<OpcionTecnico> tecnicos = List.of();
    private LocalDate desde;
    private LocalDate hasta;
    private String estado;
    private String prioridad;
    private String tecnico;
    private Reporte reporte;

    @PostConstruct
    public void cargarTecnicos() {
        try {
            new DelegateReportes().verificarAcceso(SesionActual.rfc());
            tecnicos = new DelegateUsuario().listarSoportesTecnicos().stream()
                    .map(u -> new OpcionTecnico(u.getRfc(), u.getNombre() + " " + u.getApellidos() + " · " + u.getRfc()))
                    .toList();
        } catch (RuntimeException error) {
            LOG.log(Level.WARNING, "No se pudieron cargar los técnicos para reportes", error);
            mensaje("No se pudieron cargar los técnicos.");
        }
    }

    public void generar() {
        reporte = null;
        try {
            reporte = new DelegateReportes().generarReporte(
                    SesionActual.rfc(), desde, hasta, estado, prioridad, tecnico);
        } catch (IllegalArgumentException error) {
            mensaje(error.getMessage());
        } catch (RuntimeException error) {
            LOG.log(Level.SEVERE, "No se pudo generar el reporte", error);
            mensaje("No se pudo generar el reporte. Intenta nuevamente.");
        }
    }

    public void exportar() throws IOException {
        if (!isTieneDatos()) {
            return;
        }
        byte[] archivo;
        try {
            new DelegateReportes().verificarAcceso(SesionActual.rfc());
            archivo = ReporteExcel.generar(reporte);
        } catch (IllegalArgumentException error) {
            mensaje(error.getMessage());
            return;
        } catch (RuntimeException | IOException error) {
            LOG.log(Level.SEVERE, "No se pudo exportar el reporte", error);
            mensaje("No se pudo descargar el reporte. Intenta nuevamente.");
            return;
        }
        FacesContext contexto = FacesContext.getCurrentInstance();
        var respuesta = contexto.getExternalContext();
        respuesta.responseReset();
        respuesta.setResponseContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        respuesta.setResponseHeader("Content-Disposition", "attachment; filename=\"reporte-sigeti.xlsx\"");
        respuesta.setResponseHeader("Cache-Control", "no-store");
        respuesta.setResponseContentLength(archivo.length);
        contexto.responseComplete();
        respuesta.getResponseOutputStream().write(archivo);
        respuesta.responseFlushBuffer();
    }

    private void mensaje(String detalle) {
        FacesContext.getCurrentInstance().addMessage(null,
                new FacesMessage(FacesMessage.SEVERITY_ERROR, detalle, null));
    }

    public boolean isTieneDatos() { return reporte != null && reporte.resumen().total() > 0; }
    public Reporte getReporte() { return reporte; }
    public List<String> getEstados() { return FacadeReportes.ESTADOS; }
    public List<String> getPrioridades() { return FacadeReportes.PRIORIDADES; }
    public List<OpcionTecnico> getTecnicos() { return tecnicos; }
    public LocalDate getDesde() { return desde; }
    public void setDesde(LocalDate desde) { this.desde = desde; }
    public LocalDate getHasta() { return hasta; }
    public void setHasta(LocalDate hasta) { this.hasta = hasta; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getPrioridad() { return prioridad; }
    public void setPrioridad(String prioridad) { this.prioridad = prioridad; }
    public String getTecnico() { return tecnico; }
    public void setTecnico(String tecnico) { this.tecnico = tecnico; }
}
