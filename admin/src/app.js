import { initializeApp } from 'firebase/app'
import { initializeAppCheck, ReCaptchaEnterpriseProvider } from 'firebase/app-check'
import { connectAuthEmulator, getAuth, GoogleAuthProvider, onAuthStateChanged, signInWithPopup, signOut } from 'firebase/auth'
import {
  collection, connectFirestoreEmulator, deleteDoc, deleteField, doc, getDoc, getFirestore, limit, onSnapshot,
  orderBy, query, serverTimestamp, setDoc, updateDoc, writeBatch,
} from 'firebase/firestore'
import { connectStorageEmulator, getDownloadURL, getStorage, ref } from 'firebase/storage'
import { can, PERMISSIONS, ROLES } from './access.js'

// Firebase Hosting serves the project's own settings, so none are kept here. "?emulator" on localhost is for
// trying the panel against the local emulators.
const emulated = location.hostname === 'localhost' && new URLSearchParams(location.search).has('emulator')
const config = emulated
  ? { apiKey: 'demo', authDomain: 'localhost', projectId: 'demo-towalong', storageBucket: 'demo-towalong.appspot.com' }
  : await fetch('/__/firebase/init.json').then((response) => response.json())

const app = initializeApp(config)
// App Check: the reCAPTCHA Enterprise key for this site (it is public). Fill it in before enforcing App Check
// for Firestore or Storage, or the panel is locked out with everyone else.
const APP_CHECK_SITE_KEY = ''
if (APP_CHECK_SITE_KEY && !emulated) {
  initializeAppCheck(app, { provider: new ReCaptchaEnterpriseProvider(APP_CHECK_SITE_KEY), isTokenAutoRefreshEnabled: true })
}
const auth = getAuth(app)
const db = getFirestore(app)
const storage = getStorage(app)
if (emulated) {
  connectAuthEmulator(auth, 'http://localhost:9099', { disableWarnings: true })
  connectFirestoreEmulator(db, 'localhost', 8080)
  connectStorageEmulator(storage, 'localhost', 9199)
}

const root = document.getElementById('app')

// Everything on the page goes in as text, never as HTML: names and addresses are typed by the public.
function h(tag, props = {}, ...children) {
  const element = document.createElement(tag)
  for (const [key, value] of Object.entries(props)) {
    if (key.startsWith('on')) element.addEventListener(key.slice(2), value)
    else if (value !== false && value != null) element.setAttribute(key, value === true ? '' : value)
  }
  element.append(...children.flat(Infinity).filter((child) => child != null && child !== false))
  return element
}

const button = (label, onclick, kind = '') => h('button', { class: kind, onclick }, label)
const badge = (status) => h('span', { class: `badge ${status.toLowerCase()}` }, title(status))
const title = (text) => text.charAt(0) + text.slice(1).toLowerCase().replaceAll('_', ' ')

const state = {
  user: null, role: null, tab: 'companies', filter: 'PENDING', open: null,
  companies: null, jobs: null, admins: null, details: {}, error: '',
}
let stop = []

/** Runs a write and shows why it failed, if it did. */
async function act(work) {
  state.error = ''
  try {
    await work()
  } catch (error) {
    state.error = error.code === 'permission-denied' ? "Your role doesn't allow that." : error.message
  }
  render()
}

function watch(source, key) {
  stop.push(onSnapshot(source, (snapshot) => {
    state[key] = snapshot.docs.map((found) => ({ id: found.id, ...found.data() }))
    render()
  }, (error) => {
    state.error = error.message
    render()
  }))
}

function unwatch() {
  stop.forEach((end) => end())
  stop = []
  Object.assign(state, { role: null, companies: null, jobs: null, admins: null, details: {}, open: null, error: '' })
}

onAuthStateChanged(auth, (user) => {
  unwatch()
  state.user = user
  if (!user) return render()
  // A role that changes or is taken away applies at once.
  stop.push(onSnapshot(doc(db, 'admins', user.email?.toLowerCase() ?? '-'), (found) => {
    const role = found.data()?.role ?? 'NONE'
    if (role === state.role) return
    stop.splice(1).forEach((end) => end())
    Object.assign(state, { role, companies: null, jobs: null, admins: null, details: {}, open: null, tab: 'companies' })
    if (can(role, 'viewCompanies')) watch(collection(db, 'companies'), 'companies')
    if (can(role, 'viewJobs')) watch(query(collection(db, 'jobs'), orderBy('createdAt', 'desc'), limit(100)), 'jobs')
    if (can(role, 'manageTeam')) watch(collection(db, 'admins'), 'admins')
    render()
  }, () => {
    state.role = 'NONE'
    render()
  }))
  render()
})

function render() {
  root.replaceChildren(...[page()].flat(Infinity).filter(Boolean))
}

function page() {
  if (!state.user) {
    return h('div', { class: 'gate' },
      h('h1', {}, 'TowAlong admin'),
      button('Sign in with Google', () => act(() => signInWithPopup(auth, new GoogleAuthProvider())), 'primary'),
      state.error && h('p', { class: 'error' }, state.error))
  }
  if (state.role === null) return h('div', { class: 'gate' }, h('p', {}, 'Loading…'))
  if (!ROLES[state.role]) {
    return h('div', { class: 'gate' },
      h('h1', {}, 'No access'),
      h('p', {}, `${state.user.email} is not an admin. Ask an owner to add this address.`),
      button('Sign out', () => signOut(auth)))
  }
  const tabs = [['companies', 'Companies', 'viewCompanies'], ['jobs', 'Jobs', 'viewJobs'], ['team', 'Team', 'manageTeam']]
    .filter(([, , needs]) => can(state.role, needs))
  return [
    h('header', {},
      h('strong', {}, 'TowAlong admin'),
      h('nav', {}, tabs.map(([key, label]) => button(label, () => {
        state.tab = key
        state.open = null
        state.error = ''
        render()
      }, state.tab === key ? 'tab selected' : 'tab'))),
      h('span', { class: 'who' }, `${state.user.email} · ${ROLES[state.role]}`),
      button('Sign out', () => signOut(auth))),
    h('main', {},
      state.error && h('p', { class: 'error', role: 'alert' }, state.error),
      state.tab === 'jobs' ? jobs() : state.tab === 'team' ? team() : companies()),
  ]
}

// Companies

const FILTERS = ['PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED']

function companies() {
  if (!state.companies) return h('p', {}, 'Loading…')
  const shown = state.companies.filter((c) => c.status === state.filter)
  const count = (status) => state.companies.filter((c) => c.status === status).length
  return [
    h('div', { class: 'filters' }, FILTERS.map((status) => button(`${title(status)} (${count(status)})`, () => {
      state.filter = status
      state.open = null
      render()
    }, status === state.filter ? 'chip selected' : 'chip'))),
    shown.length === 0 && h('p', { class: 'muted' }, `No ${state.filter.toLowerCase()} companies.`),
    shown.map(company),
  ]
}

function company(c) {
  const open = state.open === c.id
  return h('article', {},
    h('div', { class: 'row' },
      h('div', { class: 'grow' },
        h('h2', {}, c.businessName), h('p', { class: 'muted' }, `${title(c.truckType)}, up to ${c.maxWeightKg} kg`)),
      badge(c.status),
      button(open ? 'Hide' : 'Details', () => openCompany(open ? null : c))),
    open && companyDetails(c),
    h('div', { class: 'actions' }, companyActions(c)))
}

function openCompany(c) {
  state.open = c?.id ?? null
  if (c) loadDetails(c)
  render()
}

/** The person behind the account and, for those who may see them, links to the documents. */
async function loadDetails(c) {
  const details = { contact: null, documents: null }
  state.details[c.id] = details
  const user = await getDoc(doc(db, 'users', c.id)).catch(() => null)
  details.contact = user?.data() ?? {}
  if (can(state.role, 'viewDocuments')) {
    details.documents = await Promise.all(Object.entries(c.documents ?? {}).map(async ([kind, path]) => ({
      kind, url: await getDownloadURL(ref(storage, path)).catch(() => null),
    })))
  }
  render()
}

function companyDetails(c) {
  const details = state.details[c.id]
  if (!details?.contact) return h('p', { class: 'muted' }, 'Loading…')
  return h('div', { class: 'details' },
    h('p', {}, `Contact: ${details.contact.name ?? 'Unknown'}, ${details.contact.phone ?? 'no phone'}`),
    can(state.role, 'viewDocuments') && (details.documents ?? []).map(({ kind, url }) =>
      url ? h('a', { href: url, target: '_blank', rel: 'noopener noreferrer' }, title(kind)) : h('span', {}, `${title(kind)}: missing`)))
}

function companyActions(c) {
  const company = doc(db, 'companies', c.id)
  const setStatus = (status) => act(() => updateDoc(company, { status }))
  const actions = []
  if (can(state.role, 'review') && ['PENDING', 'REJECTED'].includes(c.status)) {
    actions.push(button('Approve', () => confirm(`Approve ${c.businessName}?`) && setStatus('APPROVED'), 'primary'))
    if (c.status === 'PENDING') {
      actions.push(button('Reject', () => confirm(`Reject ${c.businessName}? They can apply again.`) && setStatus('REJECTED')))
    }
  }
  if (can(state.role, 'suspend')) {
    if (c.status === 'SUSPENDED') {
      actions.push(button('Lift suspension', () => confirm(`Let ${c.businessName} back in?`) &&
        act(() => updateDoc(company, { status: c.suspendedFrom ?? 'APPROVED', suspendedFrom: deleteField() }))))
    } else {
      actions.push(button('Suspend', () => confirm(`Suspend ${c.businessName}? They lose access to the app at once.`) &&
        act(() => {
          // Their listing goes too, so that customers stop seeing the truck.
          const batch = writeBatch(db)
          batch.update(company, { status: 'SUSPENDED', suspendedFrom: c.status })
          batch.delete(doc(db, 'trips', c.id))
          return batch.commit()
        }), 'danger'))
    }
  }
  return actions
}

// Jobs

// Nobody took it in time; the apps and the rules work this out the same way.
const statusOf = (job) => ['OPEN', 'DECLINED'].includes(job.status) &&
  Date.now() >= (job.scheduledFor > 0 ? job.scheduledFor + 3600000 : job.createdAt + 86400000) ? 'EXPIRED' : job.status

function jobs() {
  if (!state.jobs) return h('p', {}, 'Loading…')
  if (state.jobs.length === 0) return h('p', { class: 'muted' }, 'No jobs yet.')
  const names = new Map((state.companies ?? []).map((c) => [c.id, c.businessName]))
  return [h('p', { class: 'muted' }, 'The latest 100.'), state.jobs.map((job) => {
    const open = state.open === job.id
    const contacts = state.details[job.id]
    return h('article', {},
      h('div', { class: 'row' },
        h('div', { class: 'grow' },
          h('h2', {}, `${job.pickupName} → ${job.dropoffName}`),
          h('p', { class: 'muted' }, `${job.make} ${job.model}${job.moreVehicles?.length ? ` and ${job.moreVehicles.length} more` : ''} · ${names.get(job.providerId || job.offeredTo) ?? 'No company yet'}`)),
        badge(statusOf(job)),
        button(open ? 'Hide' : 'Contacts', () => openJob(open ? null : job.id))),
      open && h('div', { class: 'details' }, !contacts ? h('p', { class: 'muted' }, 'Loading…') : contacts.map((line) => h('p', {}, line))),
      can(state.role, 'cancelJobs') && ['OPEN', 'DECLINED', 'ACCEPTED', 'EN_ROUTE', 'AT_PICKUP', 'LOADED', 'IN_TRANSIT', 'ARRIVED'].includes(statusOf(job)) &&
        h('div', { class: 'actions' }, button('Cancel job', () => confirm('Cancel this job? Neither side can undo it.') &&
          act(() => updateDoc(doc(db, 'jobs', job.id), { status: 'CANCELLED' })), 'danger')))
  })]
}

async function openJob(id) {
  state.open = id
  render()
  if (!id) return
  const pickup = await getDoc(doc(db, 'jobs', id, 'private', 'pickup')).catch(() => null)
  const contacts = await Promise.all([['customer', 'Customer'], ['provider', 'Company']].map(async ([side, label]) => {
    const found = await getDoc(doc(db, 'jobs', id, 'contacts', side)).catch(() => null)
    return found?.exists() ? `${label}: ${found.data().name}, ${found.data().phone}` : `${label}: none`
  }))
  state.details[id] = pickup?.exists() ? [`Pick-up: ${pickup.data().pickupName}`, ...contacts] : contacts
  render()
}

// Team

function roleSelect(chosen, onchange, disabled = false) {
  const select = h('select', { 'aria-label': 'Role', disabled, onchange: (event) => onchange?.(event.target.value) },
    Object.entries(ROLES).map(([value, label]) => h('option', { value }, label)))
  select.value = chosen
  return select
}

// Kept across redraws, so that a change elsewhere doesn't clear what is being typed.
const email = h('input', { type: 'email', placeholder: 'name@gmail.com', required: true, 'aria-label': 'Google account email' })
const newRole = roleSelect('REVIEWER')

function addAdmin(event) {
  event.preventDefault()
  const address = email.value.trim().toLowerCase()
  if (state.admins.some((a) => a.id === address)) {
    state.error = 'They are already on the team.'
    return render()
  }
  act(async () => {
    await setDoc(doc(db, 'admins', address), { role: newRole.value, addedBy: state.user.email, addedAt: serverTimestamp() })
    email.value = ''
  })
}

function team() {
  if (!state.admins) return h('p', {}, 'Loading…')
  const me = state.user.email.toLowerCase()
  return [
    h('form', { onsubmit: addAdmin }, email, newRole, h('button', { class: 'primary' }, 'Add admin')),
    h('p', { class: 'muted' }, 'They sign in here with that Google account. You cannot change or remove yourself.'),
    state.admins.map((admin) => h('article', { class: 'row' },
      h('div', { class: 'grow' }, admin.id),
      roleSelect(admin.role, (role) => act(() => updateDoc(doc(db, 'admins', admin.id), { role })), admin.id === me),
      admin.id !== me && button('Remove', () => confirm(`Remove ${admin.id}?`) && act(() => deleteDoc(doc(db, 'admins', admin.id))), 'danger'))),
    h('h3', {}, 'What each role can do'),
    h('table', {},
      h('thead', {}, h('tr', {}, h('th', {}, ''), Object.values(ROLES).map((label) => h('th', {}, label)))),
      h('tbody', {}, PERMISSIONS.map((p) => h('tr', {}, h('td', {}, p.label),
        Object.keys(ROLES).map((role) => h('td', { 'aria-label': p.roles.includes(role) ? 'Yes' : 'No' }, p.roles.includes(role) ? '✓' : '–')))))),
  ]
}

render()
