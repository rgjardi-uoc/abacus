import { createRouter, createWebHistory } from 'vue-router'
import { auth } from './auth/session.js'
import { errorText } from './auth/api.js'
import LoginView from './views/LoginView.vue'
import RegisterView from './views/RegisterView.vue'
import HomeView from './views/HomeView.vue'
import UsersView from './views/UsersView.vue'
import UserView from './views/UserView.vue'
import EmployeesView from './views/EmployeesView.vue'
import EmployeeView from './views/EmployeeView.vue'
import DepartmentsView from './views/DepartmentsView.vue'
import DepartmentView from './views/DepartmentView.vue'
import BudgetsView from './views/BudgetsView.vue'
import BudgetCreateView from './views/BudgetCreateView.vue'
import BudgetView from './views/BudgetView.vue'
import CostSettingsView from './views/CostSettingsView.vue'
import ScenariosView from './views/ScenariosView.vue'
import ScenarioCreateView from './views/ScenarioCreateView.vue'
import ScenarioView from './views/ScenarioView.vue'
import ScenarioComparisonView from './views/ScenarioComparisonView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/acceso', name: 'login', component: LoginView, meta: { title: 'Iniciar sesión' } },
    { path: '/registro', name: 'register', component: RegisterView, meta: { title: 'Crear cuenta' } },
    { path: '/', name: 'home', component: HomeView, meta: { requiresAuth: true, title: 'Inicio' } },
    { path: '/empleados', name: 'employees', component: EmployeesView, meta: { requiresAuth: true, title: 'Empleados' } },
    { path: '/empleados/nuevo', name: 'employee-create', component: EmployeeView, meta: { requiresAuth: true, title: 'Nuevo empleado' } },
    { path: '/empleados/:id', name: 'employee-detail', component: EmployeeView, meta: { requiresAuth: true, title: 'Ficha de empleado' } },
    { path: '/departamentos', name: 'departments', component: DepartmentsView, meta: { requiresAuth: true, title: 'Departamentos' } },
    { path: '/departamentos/nuevo', name: 'department-create', component: DepartmentView, meta: { requiresAuth: true, title: 'Nuevo departamento' } },
    { path: '/departamentos/:id', name: 'department-detail', component: DepartmentView, meta: { requiresAuth: true, title: 'Detalle del departamento' } },
    { path: '/presupuestos', name: 'budgets', component: BudgetsView, meta: { requiresAuth: true, title: 'Presupuestos' } },
    { path: '/presupuestos/nuevo', name: 'budget-create', component: BudgetCreateView, meta: { requiresAuth: true, title: 'Crear presupuesto' } },
    { path: '/presupuestos/:id', name: 'budget-detail', component: BudgetView, meta: { requiresAuth: true, title: 'Detalle de presupuesto' } },
    { path: '/escenarios', name: 'scenarios', component: ScenariosView, meta: { requiresAuth: true, title: 'Escenarios' } },
    { path: '/escenarios/nuevo', name: 'scenario-create', component: ScenarioCreateView, meta: { requiresAuth: true, title: 'Nuevo escenario' } },
    { path: '/escenarios/:id', name: 'scenario-detail', component: ScenarioView, meta: { requiresAuth: true, title: 'Detalle del escenario' } },
    { path: '/comparador', name: 'scenario-comparison', component: ScenarioComparisonView, meta: { requiresAuth: true, title: 'Comparador' } },
    { path: '/administracion/costes', name: 'cost-settings', component: CostSettingsView, meta: { requiresAuth: true, admin: true, title: 'Configuración de costes' } },
    { path: '/administracion/usuarios', name: 'users', component: UsersView, meta: { requiresAuth: true, admin: true, title: 'Usuarios' } },
    { path: '/administracion/usuarios/:id', name: 'user-detail', component: UserView, meta: { requiresAuth: true, admin: true, title: 'Editar cuenta' } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const sessionWasReady = auth.state.ready
  await auth.initialize()
  if (to.meta.requiresAuth) {
    if (!auth.state.accessToken) return { name: 'login' }
    if (sessionWasReady) {
      const token = auth.state.accessToken
      try { await auth.verify() }
      catch (error) {
        if (auth.state.accessToken === token) auth.clear(errorText(error))
        return { name: 'login' }
      }
    }
    if (to.meta.admin && auth.state.user?.role !== 'ADMIN') {
      auth.state.notice = 'La administración está reservada a los administradores.'
      return { name: 'home' }
    }
  } else if (auth.state.user) return { name: 'home' }
})

router.afterEach((to) => { document.title = `${to.meta.title ?? 'Inicio'} - Abacus` })
export default router
