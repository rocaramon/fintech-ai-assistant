package dev.fintech.assistant;

import java.util.List;

final class EvaluationDataset {
    record Case(String name, String accountId, String question,
                String expectedTransactionId, String expectedAnswerTerm,
                Boolean expectedHumanReview, String reference) {}

    static List<Case> cases() {
        return List.of(
                new Case("RAG: SPEI fee", "DEMO-001",
                        "¿Cuánto cobra el banco por una transferencia SPEI?", null, "5 MXN", false, "Enviar un SPEI completado cuesta 5 MXN; recibirlo es gratuito."),
                new Case("RAG: known error code", "DEMO-001",
                        "¿Qué significa el código E001?", null, "saldo disponible insuficiente", false, "E001 significa saldo disponible insuficiente."),
                new Case("RAG: unknown error code", "DEMO-001",
                        "¿Qué significa el código E999?", null, "document", true, "E999 no está documentado y requiere revisión humana."),
                new Case("Ledger: exact transaction", "DEMO-001",
                        "Muéstrame TX002", "TX002", null, false, "TX002 es una compra rechazada en Amazon por 980.90 MXN, código E001."),
                new Case("Ledger: latest declined purchase", "DEMO-001",
                        "¿Cuál fue mi última compra rechazada?", "TX002", null, false, "La última compra rechazada es TX002, Amazon, 980.90 MXN."),
                new Case("Mixed: transaction and error policy", "DEMO-001",
                        "¿Qué significa el código E001 de TX002?", "TX002",
                        "saldo disponible insuficiente", false, "E001 en TX002 significa saldo disponible insuficiente."));
    }
}
