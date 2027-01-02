// What the two sides of a tow are told. The customer's wording of each step, by the language of their phone.
const MESSAGES = {
  en: {
    DECLINED: () => ['Booking not accepted', 'The driver you booked didn\'t accept. Open to send it to any truck nearby.'],
    EN_ROUTE: (j) => ['Your tow truck is on the way', `Heading to ${j.pickup}.`],
    AT_PICKUP: (j) => ['Your tow truck has arrived', `${j.company} is at ${j.pickup}.`],
    LOADED: (j) => ['Vehicle loaded', `Your ${j.vehicle} is on the truck.`],
    IN_TRANSIT: (j) => ['On the way to drop-off', `Heading to ${j.dropoff}.`],
    ARRIVED: (j) => ['Arrived at drop-off', `Your ${j.vehicle} is at ${j.dropoff}.`],
    DELIVERED: (j) => ['Delivered', `Your ${j.vehicle} was delivered. Open to see the photo and rate the tow.`],
    someone: 'A towing company',
  },
  fr: {
    DECLINED: () => ['Réservation refusée', 'Le conducteur réservé n’a pas accepté. Ouvrez pour l’envoyer à toute remorqueuse à proximité.'],
    EN_ROUTE: (j) => ['Votre remorqueuse est en route', `Direction : ${j.pickup}.`],
    AT_PICKUP: (j) => ['Votre remorqueuse est arrivée', `${j.company} est à ${j.pickup}.`],
    LOADED: (j) => ['Véhicule chargé', `Votre ${j.vehicle} est sur le camion.`],
    IN_TRANSIT: (j) => ['En route vers la destination', `Direction : ${j.dropoff}.`],
    ARRIVED: (j) => ['Arrivé à destination', `Votre ${j.vehicle} est à ${j.dropoff}.`],
    DELIVERED: (j) => ['Livraison terminée', `Votre ${j.vehicle} a été livré. Ouvrez pour voir la photo et noter le service.`],
    someone: 'Une entreprise de remorquage',
  },
}

/** The title and body for a job that has just reached its status, or null where there is nothing to say. */
export function messageFor(job, company, language) {
  const words = MESSAGES[language] ?? MESSAGES.en
  const write = words[job.status]
  if (typeof write !== 'function') return null
  const [title, body] = write({
    company: company || words.someone,
    vehicle: `${job.make} ${job.model}`.trim(),
    pickup: job.pickupName,
    dropoff: job.dropoffName,
  })
  return { title, body }
}

// Android phones are known by their installation, iPhones by a registration token.
const address = (id, platform) => (platform === 'ANDROID' ? { fid: id } : { token: id })

const GONE = ['messaging/registration-token-not-registered', 'messaging/invalid-registration-token', 'messaging/installation-id-not-registered']

async function send(userId, jobId, message, { db, messaging }) {
  const devices = await db.collection(`users/${userId}/devices`).get()
  if (devices.empty) return

  const sent = await messaging.sendEach(
    devices.docs.map((device) => ({
      ...address(device.id, device.data().platform),
      notification: message(device.data().language),
      // Read by the app to open this job when the notification is pressed.
      data: { jobId },
      android: { priority: 'high', notification: { channelId: 'jobs' } },
      apns: { payload: { aps: { sound: 'default' } } },
    })),
  )

  // A phone the app has been removed from is forgotten.
  await Promise.all(
    sent.responses.map((response, i) => (GONE.includes(response.error?.code) ? devices.docs[i].ref.delete() : null)),
  )
}

const CHOSEN = {
  en: (vehicle) => ({ title: 'Your quote was accepted', body: `${vehicle}. Open for the addresses.` }),
  fr: (vehicle) => ({ title: 'Votre devis est accepté', body: `${vehicle}. Ouvrez pour voir les adresses.` }),
}

const QUOTED = {
  en: (q) => ({ title: 'New quote', body: `${q.company}: $${q.priceCad}. Open to compare and choose.` }),
  fr: (q) => ({ title: 'Nouveau devis', body: `${q.company} : ${q.priceCad} $. Ouvrez pour comparer et choisir.` }),
}

/** Tells the customer of a truck's quote, and again if its price changes. */
export async function notifyOfQuote(before, after, jobId, services) {
  if (!after || before?.priceCad === after.priceCad) return
  const job = (await services.db.doc(`jobs/${jobId}`).get()).data()
  if (job?.status !== 'OPEN') return
  await send(job.customerId, jobId, (language) => (QUOTED[language] ?? QUOTED.en)(after), services)
}

// Said as other stops come to be, or no longer are, before a customer's own.
const STOPS = {
  en: (n, more) =>
    n === 0
      ? { title: 'You are next', body: 'Your driver has no other stop before yours.' }
      : { title: more ? 'Your driver is making a stop first' : 'Your driver is getting closer', body: `Stops before yours: ${n}.` },
  fr: (n, more) =>
    n === 0
      ? { title: 'Vous êtes le prochain', body: 'Aucun autre arrêt avant le vôtre.' }
      : { title: more ? 'Votre conducteur fait d’abord un arrêt' : 'Votre conducteur se rapproche', body: `Arrêts avant le vôtre : ${n}.` },
}

export async function notifyCustomer(before, after, jobId, services) {
  const [was, ahead] = [before.stopsBefore ?? 0, after.stopsBefore ?? 0]
  if (was !== ahead && before.status === after.status) {
    return send(after.customerId, jobId, (language) => (STOPS[language] ?? STOPS.en)(ahead, ahead > was), services)
  }
  if (before.status === after.status) return
  // The customer chose, so it is the truck that hasn't heard.
  if (before.status === 'OPEN' && after.status === 'ACCEPTED') {
    const vehicle = `${after.make} ${after.model}`.trim()
    return send(after.providerId, jobId, (language) => (CHOSEN[language] ?? CHOSEN.en)(vehicle), services)
  }
  if (!messageFor(after, '', 'en')) return

  const company = after.providerId
    ? (await services.db.doc(`companies/${after.providerId}`).get()).data()?.businessName
    : ''
  await send(after.customerId, jobId, (language) => messageFor(after, company, language), services)
}

const BOOKED = {
  en: (j) => ({ title: 'New booking request', body: `${[j.vehicle, j.from === j.to ? j.from && `within ${j.from}` : [j.from, j.to].filter(Boolean).join(' to ')].filter(Boolean).join(', ')}. Open to send a quote or decline.` }),
  fr: (j) => ({ title: 'Nouvelle réservation', body: `${[j.vehicle, j.from === j.to ? j.from && `à ${j.from}` : [j.from, j.to].filter(Boolean).join(' vers ')].filter(Boolean).join(', ')}. Ouvrez pour envoyer un devis ou refuser.` }),
}

/** Tells the one truck a customer booked, which nobody else can answer for. */
export async function notifyBookedTruck(job, jobId, services) {
  if (!job.offeredTo || job.status !== 'OPEN') return
  // Only the towns: a truck learns the addresses by accepting.
  const about = { vehicle: `${job.make} ${job.model}`.trim(), from: job.pickupCity, to: job.dropoffCity }
  await send(job.offeredTo, jobId, (language) => (BOOKED[language] ?? BOOKED.en)(about), services)
}
