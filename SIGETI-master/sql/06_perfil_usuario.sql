-- Completa los campos del perfil en bases nuevas y existentes.
USE sigeti_sprint1;

SELECT COALESCE(
    CONCAT('ALTER TABLE usuario ', GROUP_CONCAT(cambio.ddl ORDER BY cambio.orden SEPARATOR ', ')),
    'DO 0'
) INTO @sigeti_perfil_ddl
FROM (
    SELECT 1 AS orden, 'area_experto' AS columna, 'ADD COLUMN area_experto VARCHAR(100) NULL' AS ddl
    UNION ALL SELECT 2, 'municipio', 'ADD COLUMN municipio VARCHAR(80) NULL'
    UNION ALL SELECT 3, 'area', 'ADD COLUMN area VARCHAR(80) NULL'
    UNION ALL SELECT 4, 'edificio', 'ADD COLUMN edificio VARCHAR(80) NULL'
    UNION ALL SELECT 5, 'telefono', 'ADD COLUMN telefono VARCHAR(15) NULL'
) AS cambio
WHERE NOT EXISTS (
    SELECT 1
    FROM information_schema.COLUMNS AS columna
    WHERE columna.TABLE_SCHEMA = DATABASE()
      AND columna.TABLE_NAME = 'usuario'
      AND columna.COLUMN_NAME = cambio.columna
);

PREPARE sigeti_perfil FROM @sigeti_perfil_ddl;
EXECUTE sigeti_perfil;
DEALLOCATE PREPARE sigeti_perfil;
SET @sigeti_perfil_ddl = NULL;
