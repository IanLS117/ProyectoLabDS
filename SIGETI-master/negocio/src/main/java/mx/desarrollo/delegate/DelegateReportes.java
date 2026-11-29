package mx.desarrollo.delegate;

import java.time.LocalDate;
import mx.desarrollo.facade.FacadeReportes;
import mx.desarrollo.facade.FacadeReportes.Reporte;

public class DelegateReportes {
    private final FacadeReportes facade = new FacadeReportes();

    public Reporte generarReporte(String rfc, LocalDate desde, LocalDate hasta, String estado,
                                  String prioridad, String tecnico) {
        return facade.generar(rfc, desde, hasta, estado, prioridad, tecnico);
    }

    public void verificarAcceso(String rfc) {
        facade.verificarAcceso(rfc);
    }
}
