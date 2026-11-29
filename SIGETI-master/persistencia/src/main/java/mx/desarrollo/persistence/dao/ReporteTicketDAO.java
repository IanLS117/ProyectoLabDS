package mx.desarrollo.persistence.dao;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;
import mx.desarrollo.entity.Usuario;
import mx.desarrollo.persistence.persistence.HibernateUtil;

public class ReporteTicketDAO {
    private final Supplier<EntityManager> entityManagers;

    public ReporteTicketDAO() {
        this(HibernateUtil::getEntityManager);
    }

    ReporteTicketDAO(Supplier<EntityManager> entityManagers) {
        this.entityManagers = entityManagers;
    }

    public record Fila(String rfcTecnico, String nombre, String apellidos, String estado, String categoria,
                       LocalDateTime creacion, LocalDateTime primeraAtencion, LocalDateTime cierre) {
    }

    public void verificarAcceso(String rfc) {
        try (EntityManager em = entityManagers.get()) {
            exigirAdministrador(em, rfc);
        }
    }

    public List<Fila> consultar(String rfc, LocalDateTime desde, LocalDateTime hastaExclusiva,
                                String estado, String prioridad, String tecnico) {
        try (EntityManager em = entityManagers.get()) {
            exigirAdministrador(em, rfc);
            return em.createQuery("""
                    SELECT new mx.desarrollo.persistence.dao.ReporteTicketDAO$Fila(
                        u.rfc, u.nombre, u.apellidos, t.estado, tipo.nombre, t.fechaCreacion,
                        (SELECT MIN(b.fechaHora) FROM BitacoraTicket b
                         WHERE b.ticket = t AND b.tipoEvento = 'ESTADO'
                           AND b.valorNuevo = 'En atención' AND b.fechaHora >= t.fechaCreacion),
                        (SELECT MIN(b.fechaHora) FROM BitacoraTicket b
                         WHERE b.ticket = t AND b.tipoEvento = 'ESTADO'
                           AND b.valorNuevo = 'Terminado' AND b.fechaHora >= t.fechaCreacion))
                    FROM Ticket t
                    JOIN t.tipoIncidencia tipo
                    LEFT JOIN t.tecnico u
                    WHERE (:desde IS NULL OR t.fechaCreacion >= :desde)
                      AND (:hasta IS NULL OR t.fechaCreacion < :hasta)
                      AND (:estado IS NULL OR t.estado = :estado)
                      AND (:prioridad IS NULL OR t.prioridad = :prioridad)
                      AND (:tecnico IS NULL OR u.rfc = :tecnico)
                    ORDER BY t.idTicket
                    """, Fila.class)
                    .setParameter("desde", desde)
                    .setParameter("hasta", hastaExclusiva)
                    .setParameter("estado", estado)
                    .setParameter("prioridad", prioridad)
                    .setParameter("tecnico", tecnico)
                    .getResultList();
        }
    }

    private void exigirAdministrador(EntityManager em, String rfc) {
        Usuario usuario = rfc == null || rfc.isBlank() ? null : em.find(Usuario.class, rfc);
        if (usuario == null || !usuario.tienePermiso("administrar_tickets")) {
            throw new IllegalArgumentException("Solo el administrador puede consultar reportes.");
        }
    }
}
