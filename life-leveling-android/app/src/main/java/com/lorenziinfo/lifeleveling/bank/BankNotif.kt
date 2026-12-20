package com.lorenziinfo.lifeleveling.bank

import com.lorenziinfo.lifeleveling.data.ExpenseCategory

/**
 * Lê o texto das notificações do banco e tenta entender o valor e o tipo
 * ("Compra de R$ 32,90 APROVADA em IFOOD...", "Você recebeu uma transferência de R$ 100,00...").
 * Nada é lançado sozinho: vira um "lançamento detectado" para o jogador confirmar.
 */
object BankNotif {
    /** Apps de banco lidos (só esses; todas as outras notificações são ignoradas). */
    val PACKAGES = mapOf("com.nu.production" to "Nubank")

    data class Parsed(val amount: Double, val income: Boolean, val merchant: String)

    private val money = Regex("""R\$\s?(\d{1,3}(?:\.\d{3})*,\d{2})""")
    private val incomeWords = listOf("recebeu", "recebido", "recebida", "depósito", "deposito", "rendeu", "estorno")
    private val expenseWords = listOf("compra", "pix enviado", "pagamento", "transferência enviada", "transferencia enviada", "débito", "debito", "pagou", "saque")
    private val ignoreWords = listOf("recusad", "negad", "não aprovad", "nao aprovad", "fatura fechou", "limite", "agendad")

    fun parse(title: String, text: String): Parsed? {
        val full = "$title $text"
        val lower = full.lowercase()
        if (ignoreWords.any { lower.contains(it) }) return null
        val m = money.find(full) ?: return null
        val amount = m.groupValues[1].replace(".", "").replace(",", ".").toDoubleOrNull() ?: return null
        val income = incomeWords.any { lower.contains(it) }
        val expense = expenseWords.any { lower.contains(it) }
        if (!income && !expense) return null
        val merchant = Regex(""" em (.+?)(?: para o cart| no cart| com o cart|\.|$)""").find(text)?.groupValues?.get(1)
            ?: Regex(""" (?:para|de) ([A-ZÀ-Úa-zà-ú][^.,]{1,40})""").find(text)?.groupValues?.get(1)
            ?: ""
        return Parsed(amount, income && !expense, merchant.trim().take(40))
    }

    /** Palpite de categoria pelo nome do estabelecimento. */
    fun guessCategory(merchant: String): ExpenseCategory {
        val m = merchant.lowercase()
        return when {
            listOf("ifood", "rappi", "lanche", "burger", "pizza", "mcdonald", "bk ", "subway", "aiqfome").any { m.contains(it) } -> ExpenseCategory.DELIVERY
            listOf("mercado", "zaffari", "carrefour", "atacad", "asun", "nacional", "big ", "padaria", "unidasul").any { m.contains(it) } -> ExpenseCategory.MERCADO
            listOf("posto", "shell", "ipiranga", "petrobras", "uber", "99", "combust").any { m.contains(it) } -> ExpenseCategory.TRANSPORTE
            listOf("farmac", "drogar", "panvel", "raia", "clinica", "hospital").any { m.contains(it) } -> ExpenseCategory.SAUDE
            listOf("steam", "playstation", "xbox", "nintendo", "netflix", "spotify", "cinema", "ingresso").any { m.contains(it) } -> ExpenseCategory.LAZER
            listOf("claro", "vivo", "tim", "ceee", "equatorial", "dmae", "internet", "condom").any { m.contains(it) } -> ExpenseCategory.CONTAS
            else -> ExpenseCategory.OUTROS
        }
    }
}
