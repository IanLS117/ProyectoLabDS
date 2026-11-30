package mx.desarrollo.facade;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import mx.desarrollo.persistence.dao.ReporteTicketDAO;

public class FacadeReportes {
    public static final List<String> ESTADOS = List.of("Enviado", "En atención", "Terminado");
    public static final List<String> PRIORIDADES = List.of("Alta", "Media", "Baja");
    private static final DateTimeFormatter FECHA_CORTA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    public record Conteo(String nombre, long total) implements Serializable {
    }

    public record Tecnico(String rfc, String nombre, long total, long enviados, long enAtencion,
                           long terminados, long otros, Double promedioAtencionMin,
                           Double promedioResolucionMin) implements Serializable {
        public long activos() { return enviados + enAtencion; }
        public double porcentajeResolucion() { return total == 0 ? 0 : 100.0 * terminados / total; }
    }

    public record Reporte(LocalDateTime generadoEn, LocalDate desde, LocalDate hasta,
                          String estado, String prioridad, String rfcTecnico,
                          Tecnico resumen, List<Conteo> estados, List<Conteo> categorias,
                          List<Tecnico> tecnicos) implements Serializable {
        public String periodoRegistro() {
            if (desde == null && hasta == null) {
                return "Todos los registros";
            }
            if (desde == null) {
                return "Hasta " + hasta.format(FECHA_CORTA);
            }
            return hasta == null ? "Desde " + desde.format(FECHA_CORTA)
                    : desde.format(FECHA_CORTA) + " al " + hasta.format(FECHA_CORTA);
        }
    }

    public Reporte generar(String rfc, LocalDate desde, LocalDate hasta, String estado,
                           String prioridad, String tecnico) {
        estado = valorOpcional(estado);
        prioridad = valorOpcional(prioridad);
        tecnico = valorOpcional(tecnico);
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha inicial debe ser igual o anterior a la fecha final.");
        }
        if ((desde != null && (desde.getYear() < 1000 || desde.getYear() > 9998))
                || (hasta != null && (hasta.getYear() < 1000 || hasta.getYear() > 9998))) {
            throw new IllegalArgumentException("Selecciona un año entre 1000 y 9998.");
        }
        if (estado != null && !ESTADOS.contains(estado) || prioridad != null && !PRIORIDADES.contains(prioridad)) {
            throw new IllegalArgumentException("Selecciona un estado y una prioridad válidos.");
        }
        if (tecnico != null && tecnico.length() > 13) {
            throw new IllegalArgumentException("El RFC del técnico admite hasta 13 caracteres.");
        }
        List<ReporteTicketDAO.Fila> filas = new ReporteTicketDAO().consultar(rfc,
                desde == null ? null : desde.atStartOfDay(),
                hasta == null ? null : hasta.plusDays(1).atStartOfDay(), estado, prioridad, tecnico);
        return resumir(filas, desde, hasta, estado, prioridad, tecnico);
    }

    Reporte resumir(List<ReporteTicketDAO.Fila> filas, LocalDate desde, LocalDate hasta,
                    String estado, String prioridad, String tecnico) {
        Acumulado volumen = new Acumulado(null, "Total");
        Map<String, Long> porEstado = new LinkedHashMap<>();
        ESTADOS.forEach(nombre -> porEstado.put(nombre, 0L));
        Map<String, Long> porCategoria = new TreeMap<>();
        Map<String, Acumulado> porTecnico = new LinkedHashMap<>();
        for (ReporteTicketDAO.Fila fila : filas) {
            volumen.registrar(fila);
            porEstado.merge(fila.estado(), 1L, Long::sum);
            porCategoria.merge(fila.categoria(), 1L, Long::sum);
            porTecnico.computeIfAbsent(fila.rfcTecnico(), clave -> new Acumulado(clave,
                    clave == null ? "Sin asignar" : fila.nombre() + " " + fila.apellidos())).registrar(fila);
        }
        List<Tecnico> tecnicos = new ArrayList<>();
        porTecnico.values().forEach(t -> tecnicos.add(t.resultado()));
        tecnicos.sort(Comparator.comparing(Tecnico::nombre, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Tecnico::rfc, Comparator.nullsLast(Comparator.naturalOrder())));
        return new Reporte(LocalDateTime.now(), desde, hasta, estado, prioridad, tecnico, volumen.resultado(),
                conteos(porEstado), conteos(porCategoria), List.copyOf(tecnicos));
    }

    public void verificarAcceso(String rfc) {
        new ReporteTicketDAO().verificarAcceso(rfc);
    }

    private List<Conteo> conteos(Map<String, Long> valores) {
        return valores.entrySet().stream().map(e -> new Conteo(e.getKey(), e.getValue())).toList();
    }

    private String valorOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    private static class Acumulado {
        private final String rfc;
        private final String nombre;
        private long total;
        private long enviados;
        private long enAtencion;
        private long terminados;
        private long otros;
        private long segundosAtencion;
        private long segundosResolucion;
        private long medidosAtencion;
        private long medidosResolucion;

        Acumulado(String rfc, String nombre) {
            this.rfc = rfc;
            this.nombre = nombre;
        }

        void registrar(ReporteTicketDAO.Fila fila) {
            total++;
            switch (fila.estado()) {
                case "Enviado" -> enviados++;
                case "En atención" -> enAtencion++;
                case "Terminado" -> terminados++;
                default -> otros++;
            }
            if (fila.primeraAtencion() != null) {
                segundosAtencion += Duration.between(fila.creacion(), fila.primeraAtencion()).toSeconds();
                medidosAtencion++;
            }
            if (fila.cierre() != null) {
                segundosResolucion += Duration.between(fila.creacion(), fila.cierre()).toSeconds();
                medidosResolucion++;
            }
        }

        Tecnico resultado() {
            return new Tecnico(rfc, nombre, total, enviados, enAtencion, terminados, otros,
                    medidosAtencion == 0 ? null : segundosAtencion / 60.0 / medidosAtencion,
                    medidosResolucion == 0 ? null : segundosResolucion / 60.0 / medidosResolucion);
        }
    }
}
