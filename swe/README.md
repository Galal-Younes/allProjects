# Software Engineering - Restaurant Management System

- `SRS-v1.5.pdf` - the team software requirements specification (version 1.5, 17 December 2026).
  Actors, use cases, FR-01 to FR-33, business rules BR-01 to BR-10, NFR-01 to NFR-12, and the
  traceability appendix that maps every requirement group to the tables of the ERD.
- `diagrams/` - the diagrams below, each as PNG (200 dpi) and SVG, with the PlantUML source in
  `diagrams/sources/`.

## Diagrams

| Diagram | File | What it shows |
| --- | --- | --- |
| Use case | `diagrams/use-case-diagram.png` | The two actors of the SRS (Waiter, Admin), the ten use cases they reach, and `<<include>>` / `<<extend>>` between recording a payment, generating the invoice and reprinting it |
| Class | `diagrams/class-diagram.png` | The eleven domain classes of the team ERD with their attributes, associations and multiplicities, and the price-copying rules (BR-03, FR-16) |
| Activity 1 | `diagrams/activity-1-main-service-flow.png` | The main service flow in two swimlanes (Waiter, System): login, seating, opening the order, adding items, payment, freeing the table, invoice |
| Activity 2 | `diagrams/activity-2-place-order.png` | Placing an order in detail: dine-in or take-away, the item loop, additions, line subtotal and running total (FR-17 to FR-24, FR-33) |
| Activity 3 | `diagrams/activity-3-payment-invoice.png` | Payment and invoice: the guards (no items, second payment), cash or card, freeing the table, the invoice (FR-25 to FR-29) |
| Sequence 1 | `diagrams/sequence-1-place-order.png` | Placing an order at run time: the Waiter, the order screen and the database |
| Sequence 2 | `diagrams/sequence-2-payment-invoice.png` | Recording the payment and issuing the invoice, at run time |

Every step carries the identifier of the requirement it comes from (FR-nn) or the business rule it
enforces (BR-nn), so the diagrams can be checked against the SRS line by line. The data model they
use is in `../DB/`.

## Regenerating the diagrams

The sources are PlantUML. Download `plantuml.jar` from plantuml.com and run:

```bash
java -jar plantuml.jar -charset UTF-8 -tpng -tsvg diagrams/sources/*.puml
```
