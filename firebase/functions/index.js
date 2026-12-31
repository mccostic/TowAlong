import { initializeApp } from 'firebase-admin/app'
import { getFirestore } from 'firebase-admin/firestore'
import { getMessaging } from 'firebase-admin/messaging'
import { setGlobalOptions } from 'firebase-functions/v2'
import { onDocumentUpdated } from 'firebase-functions/v2/firestore'
import { notifyCustomer } from './notify.js'
import { countRating } from './rating.js'

initializeApp()
setGlobalOptions({ maxInstances: 10 })

export const tellCustomerOfProgress = onDocumentUpdated('jobs/{jobId}', (event) =>
  notifyCustomer(event.data.before.data(), event.data.after.data(), event.params.jobId, {
    db: getFirestore(),
    messaging: getMessaging(),
  }),
)

export const countCompanyRating = onDocumentUpdated('jobs/{jobId}', (event) =>
  countRating(event.data.before.data(), event.data.after.data(), getFirestore()),
)
