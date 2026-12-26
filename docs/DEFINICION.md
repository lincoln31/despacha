# Despacha: documento de definición

Versión 0.1 · 2026-12-26 · Responsable: Juan Esteban Collazos Valencia

## 1. Problema y objetivo
Un sistema de pedidos debe descontar inventario y avisar al cliente sin perder pedidos aunque falle una cola o un consumidor.
Es un proyecto de demostración con datos ficticios. Objetivo: mostrar Java y Go, AWS, CI/CD y arquitectura orientada a eventos.

## 2. Alcance de la versión 1
Incluye: crear y consultar pedidos, consultar productos, notificación simulada, auditoría, despliegue automático en AWS.
No incluye: frontend, usuarios y roles, pagos reales, Kubernetes, Kafka ni event sourcing.

## 3. Requisitos funcionales
| Código | Requisito |
| --- | --- |
| RF-01 | Crear un pedido con correo del cliente y una o varias líneas de producto |
| RF-02 | Rechazar el pedido si no hay stock suficiente |
| RF-03 | Consultar un pedido por id y listar por estado |
| RF-04 | Consultar productos y su stock |
| RF-05 | Avisar al cliente cuando se crea un pedido |
| RF-06 | Confirmar el pedido cuando el aviso se envía |
| RF-07 | Guardar el historial de eventos de cada pedido |

## 4. Requisitos no funcionales
| Código | Requisito | Cómo se verifica |
| --- | --- | --- |
| RNF-01 | Una petición repetida no crea dos pedidos | Prueba automática |
| RNF-02 | Ningún evento se pierde si el bus no está disponible | Patrón outbox y prueba |
| RNF-03 | Un mensaje repetido no duplica el aviso en condiciones normales | Prueba del consumidor |
| RNF-04 | Tras tres fallos el mensaje va a una dead-letter queue | Prueba de integración |
| RNF-05 | Acceso con clave; sin credenciales en el repositorio | Revisión y OIDC |
| RNF-06 | Costo dentro del plan Free de AWS | Alerta de presupuesto |

## 5. Forma de trabajo
- Sprints de dos semanas. Ajustar fechas según las horas disponibles.
- Ramas cortas `feat/DESP-n-descripcion` y pull request hacia `main`; `main` siempre despliega.
- Commits convencionales (`feat:`, `fix:`, `test:`, `docs:`, `ci:`).
- Tamaños: S (hasta medio día), M (uno o dos días), L (más de dos días).

### Listo para empezar (Definition of Ready)
Tiene objetivo, criterios de aceptación, tamaño y sin bloqueos abiertos.

### Terminado (Definition of Done)
Criterios cumplidos, pruebas en verde en CI, pull request revisado y documentación actualizada.

## 6. Riesgos
| Riesgo | Mitigación |
| --- | --- |
| El plan Free vence a los 6 meses | Crear la cuenta al llegar al despliegue; grabar demo |
| EC2 consume los créditos | Apagarla fuera de las demos; alerta de presupuesto |
| EventBridge no disponible en el plan Free | Verificar al abrir la cuenta; alternativa SNS |
| No llegar a enero | Priorizar API, consumidores y CI |

La arquitectura, los contratos y los diagramas están en `ARQUITECTURA.pdf`.
