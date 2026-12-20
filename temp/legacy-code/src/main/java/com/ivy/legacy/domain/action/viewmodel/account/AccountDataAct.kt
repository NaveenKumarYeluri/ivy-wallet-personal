package com.ivy.wallet.domain.action.viewmodel.account

import arrow.core.toOption
import com.ivy.frp.action.FPAction
import com.ivy.frp.then
import com.ivy.legacy.datamodel.Account
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.account.CalcAccIncomeExpenseAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.pure.data.ClosedTimeRange
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

class AccountDataAct @Inject constructor(
    private val exchangeAct: ExchangeAct,
    private val calcAccBalanceAct: CalcAccBalanceAct,
    private val calcAccIncomeExpenseAct: CalcAccIncomeExpenseAct
) : FPAction<AccountDataAct.Input, ImmutableList<com.ivy.legacy.data.model.AccountData>>() {

    override suspend fun Input.compose(): suspend () -> ImmutableList<com.ivy.legacy.data.model.AccountData> = suspend {
        coroutineScope {
            accounts.map { acc ->
                async {
                    val balanceDeferred = async {
                        calcAccBalanceAct(
                            CalcAccBalanceAct.Input(
                                account = acc
                            )
                        ).balance
                    }
                    val incomeExpenseDeferred = async {
                        calcAccIncomeExpenseAct(
                            CalcAccIncomeExpenseAct.Input(
                                account = acc,
                                range = range,
                                includeTransfersInCalc = includeTransfersInCalc
                            )
                        ).incomeExpensePair
                    }

                    val balance = balanceDeferred.await()
                    val balanceBaseCurrency = if (acc.asset.code != baseCurrency) {
                        exchangeAct(
                            ExchangeAct.Input(
                                data = ExchangeData(
                                    baseCurrency = baseCurrency,
                                    fromCurrency = acc.asset.code.toOption()
                                ),
                                amount = balance
                            )
                        ).getOrNull()
                    } else {
                        null
                    }
                    val incomeExpensePair = incomeExpenseDeferred.await()

                    com.ivy.legacy.data.model.AccountData(
                        account = acc,
                        balance = balance.toDouble(),
                        balanceBaseCurrency = balanceBaseCurrency?.toDouble(),
                        monthlyIncome = incomeExpensePair.income.toDouble(),
                        monthlyExpenses = incomeExpensePair.expense.toDouble(),
                    )
                }
            }.awaitAll()
        }
    } then {
        it.toImmutableList()
    }

    data class Input(
        val accounts: ImmutableList<com.ivy.data.model.Account>,
        val baseCurrency: String,
        val range: ClosedTimeRange,
        val includeTransfersInCalc: Boolean = false
    )
}
