package com.cotapass.feature.settings.ui

data class CustomsGuideSection(val title: String, val body: String, val sourceTitle: String, val sourceUrl: String)

object CustomsGuide {
    private const val ENTRY = "https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/entrada-no-brasil/"
    const val reviewedOn = "29/11/2026"
    const val declarationServiceUrl = "https://www.gov.br/pt-br/servicos/declarar-bens-para-viagem-internacional-dbv"

    val sections = listOf(
        CustomsGuideSection(
            "Cota de bagagem acompanhada",
            "A cota é de US$ 1.000 na chegada por via aérea ou marítima e de US$ 500 nas demais vias. " +
                "É individual e pode ser usada uma vez a cada intervalo de um mês. Há limites de quantidade por tipo de bem.",
            "Cota, Duty Free e limites de bagagem",
            ENTRY + "cota-de-isencao-duty-free-e-bagagem-tributavel",
        ),
        CustomsGuideSection(
            "Uso ou consumo pessoal",
            "O enquadramento depende da finalidade do bem durante a viagem, de sua natureza e quantidade e das circunstâncias da estadia. " +
                "Confira as condições antes de classificar uma compra como isenta e guarde os comprovantes.",
            "Perguntas e respostas do Guia do Viajante",
            "https://www.gov.br/receitafederal/pt-br/assuntos/aduana-e-comercio-exterior/viagens-internacionais/guia-do-viajante/perguntas-e-respostas",
        ),
        CustomsGuideSection(
            "Quando declarar",
            "Declare bens que excedam a cota ou os limites de quantidade, bens sujeitos a controle e dinheiro em espécie acima de US$ 10.000 " +
                "ou equivalente, entre os casos descritos pela Receita. Se não houver canal “Bens a Declarar” na fronteira, procure a fiscalização aduaneira.",
            "Serviço oficial para declarar bens",
            declarationServiceUrl,
        ),
        CustomsGuideSection(
            "Imposto e e-DBV",
            "No regime de bagagem, a alíquota sobre o excedente da cota é de 50%. A apuração oficial usa, em regra, o câmbio vigente " +
                "na data de transmissão da e-DBV. Use o serviço da Receita para o envio e guarde o recibo da declaração.",
            "Bens a declarar, cálculo do imposto e pagamento",
            ENTRY + "bens-a-declarar-tributacao-e-calculo-do-imposto",
        ),
    )
}
