// Who may do what in the admin panel. This decides what the page shows; firestore.rules and storage.rules
// enforce the same table, so change them together.

export const ROLES = {
  OWNER: 'Owner',
  MANAGER: 'Manager',
  REVIEWER: 'Reviewer',
  SUPPORT: 'Support',
}

export const PERMISSIONS = [
  { key: 'viewCompanies', label: 'See towing companies', roles: ['OWNER', 'MANAGER', 'REVIEWER', 'SUPPORT'] },
  { key: 'viewDocuments', label: 'Open company documents', roles: ['OWNER', 'MANAGER', 'REVIEWER'] },
  { key: 'review', label: 'Approve or reject applications', roles: ['OWNER', 'MANAGER', 'REVIEWER'] },
  { key: 'suspend', label: 'Suspend companies and lift suspensions', roles: ['OWNER', 'MANAGER'] },
  { key: 'viewJobs', label: 'See jobs and contact details', roles: ['OWNER', 'MANAGER', 'SUPPORT'] },
  { key: 'cancelJobs', label: 'Cancel jobs', roles: ['OWNER', 'MANAGER', 'SUPPORT'] },
  { key: 'manageTeam', label: 'Add and remove admins, and set their roles', roles: ['OWNER'] },
]

export const can = (role, key) => PERMISSIONS.some((p) => p.key === key && p.roles.includes(role))
