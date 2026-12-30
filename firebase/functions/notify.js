// What the customer is told as their tow moves on. The wording of each step, by the language of their phone.
const MESSAGES = {
  en: {
    ACCEPTED: (j) => ['Request accepted', `${j.company} will tow your ${j.vehicle}.`],
    EN_ROUTE: (j) => ['Your tow truck is on the way', `Heading to ${j.pickup}.`],
    AT_PICKUP: (j) => ['Your tow truck has arrived', `${j.company} is at ${j.pickup}.`],
    LOADED: (j) => ['Vehicle loaded', `Your ${j.vehicle} is on the truck.`],
    IN_TRANSIT: (j) => ['On the way to drop-off', `Heading to ${j.dropoff}.`],
    ARRIVED: (j) => ['Arrived at drop-off', `Your ${j.vehicle} is at ${j.dropoff}.`],
    DELIVERED: (j) => ['Delivered', `Your ${j.vehicle} was delivered. Open to see the photo and rate the tow.`],
    someone: 'A towing company',
  },
  fr: {
    ACCEPTED: (j) => ['Demande acceptée', `${j.company} remorquera votre ${j.vehicle}.`],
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

export async function notifyCustomer(before, after, jobId, { db, messaging }) {
  if (before.status === after.status || !messageFor(after, '', 'en')) return

  const devices = await db.collection(`users/${after.customerId}/devices`).get()
  if (devices.empty) return
  const company = after.providerId ? (await db.doc(`companies/${after.providerId}`).get()).data()?.businessName : ''

  const sent = await messaging.sendEach(
    devices.docs.map((device) => ({
      ...address(device.id, device.data().platform),
      notification: messageFor(after, company, device.data().language),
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
