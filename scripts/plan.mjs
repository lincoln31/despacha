// Plan de trabajo de Despacha. Es la fuente del tablero en Plane.
// Tarea: [código, título, tamaño, prioridad, tipo, depende de, criterio de aceptación, hecha]
export const modulos = [
  ['E0', 'Definición y gestión', 'Alcance, arquitectura y forma de trabajo'],
  ['E1', 'API de pedidos', 'Hito 1: pedidos en local con stock correcto'],
  ['E2', 'Eventos y consumidores', 'Hito 2: un pedido pasa solo a CONFIRMED'],
  ['E3', 'Resiliencia', 'Hito 3: las cinco pruebas de fallos pasan'],
  ['E4', 'CI', 'Hito 4: un pull request con errores queda bloqueado'],
  ['E5', 'AWS y despliegue', 'Hito 5: fusionar en main despliega solo'],
  ['E6', 'Presentación', 'Hito 6: README, diagramas y demo'],
  ['E7', 'Después de la versión 1', 'Mejoras sin fecha'],
];

export const tareas = [
  ['T0.1', 'Documentación del proyecto (definición y arquitectura)', 'M', 'high', 'docs', [], 'Documentos adjuntos en esta tarea', true],
  ['T0.2', 'Decidir el nombre definitivo del proyecto', 'S', 'medium', 'decision', [], 'Nombre elegido y aplicado en repositorio y documentos'],
  ['T0.3', 'Crear repositorio privado en GitHub y subir la base', 'S', 'urgent', 'devops', [], 'main en GitHub con la estructura actual', true],
  ['T0.4', 'Proteger main y plantilla de pull request', 'S', 'medium', 'devops', ['T0.3', 'T4.1'], 'No se puede fusionar con CI en rojo', true],

  ['T1.1', 'Estructura hexagonal y Docker Compose', 'M', 'high', 'tech', [], 'docker compose up levanta API y PostgreSQL', true],
  ['T1.2', 'Esquema de base de datos y productos de prueba con Flyway', 'S', 'high', 'tech', ['T1.1'], 'Migraciones aplicadas al arrancar', true],
  ['T1.3', 'POST /orders: stock, idempotencia y evento en outbox', 'L', 'urgent', 'feature', ['T1.2'], '201 creado, 200 repetido, 409 sin stock, 422 clave reutilizada', true],
  ['T1.4', 'Clave de API y errores problem+json', 'S', 'high', 'feature', ['T1.1'], '401 sin clave; errores con formato estándar', true],
  ['T1.5', 'Pruebas unitarias, de arquitectura e integración de CreateOrder', 'M', 'high', 'test', ['T1.3'], 'Suite en verde con Testcontainers', true],
  ['T1.6', 'GET /orders/{id}', 'S', 'high', 'feature', ['T1.3'], '200 con el pedido, 404 si no existe, con pruebas', true],
  ['T1.7', 'GET /orders con filtro por estado y paginación', 'M', 'medium', 'feature', ['T1.6'], 'Filtra, pagina y valida parámetros', true],
  ['T1.8', 'GET /products', 'S', 'medium', 'feature', ['T1.2'], 'Devuelve productos y stock', true],
  ['T1.9', 'Completar openapi.yaml con las consultas', 'S', 'low', 'docs', ['T1.7', 'T1.8'], 'El contrato describe todas las rutas', true],

  ['T2.1', 'Lógica del consumidor de notificaciones y contrato de order.created', 'M', 'high', 'feature', [], 'No avisa dos veces; lee el ejemplo de contracts/', true],
  ['T2.2', 'ElasticMQ y DynamoDB Local en Docker Compose', 'S', 'high', 'devops', ['T1.1'], 'Ambos servicios arrancan con las colas creadas', true],
  ['T2.3', 'Publicador del outbox con puerto EventPublisher y sustituto local', 'L', 'urgent', 'feature', ['T2.2'], 'Publica pendientes con SKIP LOCKED y marca published_at', true],
  ['T2.4', 'Adaptador DynamoDB para processed_events', 'M', 'high', 'tech', ['T2.2'], 'Escritura condicional con TTL, probada en local', true],
  ['T2.5', 'Ejecutable local que consume ElasticMQ', 'M', 'high', 'tech', ['T2.3', 'T2.4'], 'Procesa order.created y publica notification.sent', true],
  ['T2.6', 'API consume api-results y confirma el pedido', 'M', 'urgent', 'feature', ['T2.5'], 'El pedido pasa a CONFIRMED sin intervención', true],
  ['T2.7', 'Consumidor de auditoría y order_history', 'M', 'medium', 'feature', ['T2.4'], 'Historial consultable por correlationId', true],
  ['T2.8', 'Esquemas JSON de los eventos validados en Java y Go', 'M', 'medium', 'test', ['T2.3'], 'Un cambio incompatible rompe CI'],

  ['T3.1', 'Prueba: bus caído, el evento espera en outbox', 'M', 'high', 'test', ['T2.3'], 'Se publica al recuperar el bus'],
  ['T3.2', 'Prueba: evento entregado dos veces', 'S', 'high', 'test', ['T2.5'], 'Un solo aviso'],
  ['T3.3', 'Reintentos, fallos parciales y dead-letter queue', 'L', 'high', 'feature', ['T2.5'], 'Tras tres intentos queda en la DLQ'],
  ['T3.4', 'Procedimiento para reprocesar la dead-letter queue', 'S', 'medium', 'docs', ['T3.3'], 'Pasos escritos y probados en local'],
  ['T3.5', 'Logs estructurados con correlationId', 'M', 'medium', 'tech', ['T2.6'], 'Un pedido se sigue por Java y Go'],

  ['T4.1', 'Workflow de CI: pruebas Java y Go e imagen', 'M', 'high', 'devops', ['T1.5'], 'Archivo ci.yml en el repositorio', true],
  ['T4.2', 'Ejecutar CI en GitHub y corregir lo que falle', 'S', 'urgent', 'devops', ['T0.3'], 'Primer pull request en verde', true],
  ['T4.3', 'Análisis de dependencias y secretos en CI', 'S', 'medium', 'devops', ['T4.2'], 'Alertas activas en el repositorio'],

  ['T5.1', 'Crear cuenta AWS Free, MFA y alerta de presupuesto', 'S', 'high', 'devops', ['T3.3'], 'Alerta activa antes de crear recursos'],
  ['T5.2', 'Verificar EventBridge en el plan Free (alternativa SNS)', 'S', 'high', 'decision', ['T5.1'], 'Decisión registrada'],
  ['T5.3', 'Terraform: estado, rol OIDC y red', 'M', 'high', 'devops', ['T5.1'], 'GitHub entra a AWS sin claves guardadas'],
  ['T5.4', 'Terraform: bus, colas, DLQ, DynamoDB y alarmas', 'L', 'high', 'devops', ['T5.2', 'T5.3'], 'Recursos creados y destruibles'],
  ['T5.5', 'Adaptadores EventBridge y handlers Lambda', 'L', 'high', 'feature', ['T5.4'], 'Flujo completo en AWS'],
  ['T5.6', 'EC2 con Docker, rol IAM y acceso por SSM', 'M', 'high', 'devops', ['T5.3'], 'API responde /health sin puerto SSH abierto'],
  ['T5.7', 'terraform plan en CI y deploy.yml', 'L', 'high', 'devops', ['T5.4', 'T5.5', 'T5.6'], 'Fusionar en main despliega y verifica /health'],

  ['T6.1', 'README con diagramas y decisiones', 'M', 'medium', 'docs', ['T5.7'], 'Se entiende el proyecto sin preguntar'],
  ['T6.2', 'Video de demostración y capturas', 'S', 'medium', 'docs', ['T5.7'], 'Muestra el flujo y un fallo recuperado'],
  ['T6.3', 'Añadir el proyecto al portafolio', 'S', 'medium', 'docs', ['T0.2', 'T6.2'], 'Publicado solo con hechos reales'],

  ['T7.1', 'Métricas y trazas con OpenTelemetry', 'L', 'low', 'tech', ['T6.1'], 'Traza de un pedido de extremo a extremo'],
  ['T7.2', 'Pruebas de carga con k6', 'M', 'low', 'test', ['T6.1'], 'Informe con latencia y rendimiento medidos'],
  ['T7.3', 'Consumidor de alerta de stock bajo', 'M', 'low', 'feature', ['T6.1'], 'Se añade sin cambiar la API'],
  ['T7.4', 'Despliegue en Kubernetes local', 'L', 'none', 'devops', ['T6.1'], 'Manifiestos funcionando en kind'],
  ['T7.5', 'Agente de IA revisor con evaluaciones', 'L', 'none', 'feature', ['T6.1'], 'Mide aciertos y costo'],
];

export const ciclos = [
  ['Sprint 1 · API y CI', '2026-12-28', '2027-01-10', ['T0.3', 'T4.2', 'T0.4', 'T1.6', 'T1.7', 'T1.8', 'T1.9', 'T0.2']],
  ['Sprint 2 · Eventos', '2027-01-11', '2027-01-24', ['T2.2', 'T2.3', 'T2.4', 'T2.5', 'T2.6', 'T2.7', 'T2.8']],
  ['Sprint 3 · Resiliencia', '2027-01-25', '2027-02-07', ['T3.1', 'T3.2', 'T3.3', 'T3.4', 'T3.5', 'T4.3']],
  ['Sprint 4 · AWS', '2027-02-08', '2027-02-21', ['T5.1', 'T5.2', 'T5.3', 'T5.4', 'T5.5', 'T5.6', 'T5.7']],
  ['Sprint 5 · Presentación', '2027-02-22', '2027-03-07', ['T6.1', 'T6.2', 'T6.3']],
];
