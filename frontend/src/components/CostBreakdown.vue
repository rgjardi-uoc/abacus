<script setup>
import { computed } from 'vue'
import { monthNames } from '../budget/forms.js'
import { formatMoney } from '../workforce/forms.js'

const props = defineProps({
  budgetYear: { type: Number, required: true }, departments: { type: Array, required: true },
  monthlyCosts: { type: Array, required: true }, totalAnnualCost: { type: [String, Number], required: true },
  totalLabel: { type: String, default: 'Total del presupuesto' },
})
const amountFormatter = new Intl.NumberFormat('es-ES', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const rows = computed(() => [...props.departments, {
  departmentName: props.totalLabel, monthlyCosts: props.monthlyCosts, totalAnnualCost: props.totalAnnualCost,
}])
const hasWideAmounts = computed(() => rows.value.some((row) =>
  row.monthlyCosts.some((cost) => amountFormatter.format(cost).length > 9)
  || amountFormatter.format(row.totalAnnualCost).length > 13))
</script>

<template>
  <section class="cost-breakdown" :class="{ 'has-wide-amounts': hasWideAmounts }" aria-labelledby="cost-breakdown-title">
    <div class="page-heading breakdown-heading">
      <h2 id="cost-breakdown-title">Desglose por departamento y mes</h2>
    </div>
    <p class="muted breakdown-description">Ejercicio {{ budgetYear }}. Importes en euros, con dos decimales.</p>
    <div class="panel costs-table-panel">
        <table class="costs-table">
          <caption class="sr-only">Enero a diciembre de {{ budgetYear }}. Importes en euros y total anual.</caption>
          <thead><tr><th scope="col">Departamento</th><th v-for="month in monthNames" :key="month" scope="col"><abbr :title="month" :aria-label="month">{{ month.slice(0, 3) }}</abbr></th><th scope="col">Total anual</th></tr></thead>
          <tbody><tr v-for="department in departments" :key="department.departmentId">
            <th scope="row">{{ department.departmentName }}</th>
            <td v-for="(cost, month) in department.monthlyCosts" :key="month" class="numeric-cell">{{ amountFormatter.format(cost) }}</td>
            <td class="numeric-cell annual-total">{{ amountFormatter.format(department.totalAnnualCost) }}</td>
          </tr></tbody>
          <tfoot><tr><th scope="row">Total</th><td v-for="(cost, month) in monthlyCosts" :key="month" class="numeric-cell">{{ amountFormatter.format(cost) }}</td><td class="numeric-cell">{{ amountFormatter.format(totalAnnualCost) }}</td></tr></tfoot>
        </table>
    </div>
    <div class="cost-cards">
      <article v-for="row in rows" :key="row.departmentId ?? 'total'" class="panel cost-card" :class="{ 'cost-card-total': !row.departmentId }" :aria-label="row.departmentName">
        <div class="cost-card-heading">
          <h3>{{ row.departmentName }}</h3>
          <dl class="cost-card-annual"><dt>Total anual</dt><dd>{{ formatMoney(row.totalAnnualCost) }}</dd></dl>
        </div>
        <dl class="cost-card-months">
          <div v-for="(cost, month) in row.monthlyCosts" :key="month">
            <dt>{{ monthNames[month] }}</dt><dd>{{ formatMoney(cost) }}</dd>
          </div>
        </dl>
      </article>
    </div>
  </section>
</template>
