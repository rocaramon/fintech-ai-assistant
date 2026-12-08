package dev.fintech.assistant.evaluation;

import java.util.List;

public final class EvaluationDataset {
    public record Case(String name, String accountId, String question,
                String expectedTransactionId, String expectedAnswerTerm,
                Boolean expectedHumanReview, String reference) {}

    public static List<Case> cases() {
        return List.of(
                // V4: valida el fragmento 5 MXN y review; no verifica el significado ni la gratuidad de recibir SPEI.
                // V4.1: el juez compara el texto con reference; Java valida IDs exactos y review.
                new Case("RAG: SPEI fee", "DEMO-001",
                        "¿Cuánto cobra el banco por una transferencia SPEI?", null, "5 MXN", false, "Enviar un SPEI completado cuesta 5 MXN; recibirlo es gratuito."),
                // V4: valida el fragmento saldo disponible insuficiente y review; no detecta contradicciones.
                // V4.1: el juez compara el texto con reference; Java valida IDs exactos y review.
                new Case("RAG: known error code", "DEMO-001",
                        "¿Qué significa el código E001?", null, "saldo disponible insuficiente", false, "E001 significa saldo disponible insuficiente."),
                // V4: valida el fragmento document y review; no comprueba que el texto afirme que E999 es desconocido.
                // V4.1: el juez compara el texto con reference; Java valida IDs exactos y review.
                new Case("RAG: unknown error code", "DEMO-001",
                        "¿Qué significa el código E999?", null, "document", true, "E999 no está documentado y requiere revisión humana."),
                // V4: valida ID TX002 y review; no valida el comercio, importe, estado ni código en el texto.
                // V4.1: el juez compara el texto con reference; Java valida IDs exactos y review.
                new Case("Ledger: exact transaction", "DEMO-001",
                        "Muéstrame TX002", "TX002", null, false, "TX002 es una compra rechazada en Amazon por 980.90 MXN, código E001."),
                // V4: valida ID TX002 y review; no valida comercio, importe ni que el texto identifique la última compra.
                // V4.1: el juez compara el texto con reference; Java valida IDs exactos y review.
                new Case("Ledger: latest declined purchase", "DEMO-001",
                        "¿Cuál fue mi última compra rechazada?", "TX002", null, false, "La última compra rechazada es TX002, Amazon, 980.90 MXN."),
                // V4: valida ID TX002, fragmento saldo disponible insuficiente y review; no verifica el significado completo.
                // V4.1: el juez compara el texto con reference; Java valida IDs exactos y review.
                new Case("Mixed: transaction and error policy", "DEMO-001",
                        "¿Qué significa el código E001 de TX002?", "TX002",
                        "saldo disponible insuficiente", false, "E001 en TX002 significa saldo disponible insuficiente."));
    }
}
