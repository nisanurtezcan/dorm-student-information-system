import type {
  Dorm, ImportResult, InviteInfo, InviteResult, Student, StudentRequest, AvailableRoom, Contract, ContractRequest, Occupant, RoomStatusResult, Installment, PayRequest, MyContract, SessionUser, MaintenanceItem, MaintenanceStatus, PageResult, MaintenanceCreate, HousingForm, HousingRequestItem, PreviewRequest, PreviewResponse, RoomType, RoomTypeForm, DebtReport,AnnouncementForm, AnnouncementItem, BeddingForm, BeddingItem, InfoForm, InfoItem, StudentBeddingItem, StudentAnnouncement, DebtFilter, StudentCounts
} from './types'

const nativeFetch = window.fetch.bind(window)

// Every call in this file uses this fetch (it hides the global fetch inside this module)
async function fetch(input: string, init: RequestInit = {}): Promise<Response> {
  const res = await nativeFetch(input, { ...init, credentials: 'same-origin' })

  const isAuthProbe = input.startsWith('/api/auth/login') || input.startsWith('/api/auth/me')
  if (res.status === 401 && !isAuthProbe) {
    window.dispatchEvent(new Event('auth:expired'))
  }
  return res
}


async function handle<T>(res: Response, fallback: string): Promise<T> {
  if (!res.ok) {
    let message = fallback
    if (res.status === 403) message = 'You do not have permission for this action.'
    try {
      const body = await res.json()
      if (body.message) message = body.message
    } catch { /* no body: keep the default message */ }
    throw new Error(message)
  }
  if (res.status === 204) return undefined as T
  return res.json()
}

const json = { 'Content-Type': 'application/json' }

// ---- Dorm ----
export async function getDorm(): Promise<Dorm | null> {
  const res = await fetch('/api/dorm')
  if (res.status === 404) return null
  return handle<Dorm>(res, 'Dorm information could not be loaded')
}

// ---- Students ----
export async function getStudents(): Promise<Student[]> {
  return handle<Student[]>(await fetch('/api/students'), 'Students could not be loaded')
}

export async function createStudent(data: StudentRequest): Promise<Student> {
  const res = await fetch('/api/students', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<Student>(res, 'Student could not be added')
}

export async function updateStudent(id: number, data: StudentRequest): Promise<Student> {
  const res = await fetch(`/api/students/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<Student>(res, 'Student could not be updated')
}

export async function importStudents(file: File): Promise<ImportResult> {
  const form = new FormData()
  form.append('file', file)
  const res = await fetch('/api/students/import', { method: 'POST', body: form })
  return handle<ImportResult>(res, 'File could not be uploaded')
}

export async function sendInvitations(studentIds: number[]): Promise<InviteResult> {
  const res = await fetch('/api/students/invitations', {
    method: 'POST', headers: json, body: JSON.stringify({ studentIds }),
  })
  return handle<InviteResult>(res, 'Invitations could not be sent')
}

// ---- Invitation (public) ----
export async function getInvitation(token: string): Promise<InviteInfo> {
  const res = await fetch('/api/auth/invitations/check', {
    method: 'POST', headers: json, body: JSON.stringify({ token }),
  })
  return handle<InviteInfo>(res, 'The invitation link is invalid')
}

export async function acceptInvitation(token: string, password: string): Promise<void> {
  const res = await fetch('/api/auth/invitations/accept', {
    method: 'POST', headers: json, body: JSON.stringify({ token, password }),
  })
  return handle<void>(res, 'Password could not be set')
}


export async function getAvailableRooms(
  from: string, to: string, gender: string, level: number | null = null, ignoreGender = false,
  excludeContractId: number | null = null
): Promise<AvailableRoom[]> {
  const q = new URLSearchParams({ from, to, gender, ignoreGender: String(ignoreGender) })
  if (level !== null) q.set('level', String(level))
  if (excludeContractId !== null) q.set('excludeContractId', String(excludeContractId))
  return handle<AvailableRoom[]>(await fetch(`/api/contracts/available-rooms?${q}`), 'Rooms could not be loaded')
}

export async function getOccupancy(date: string): Promise<Occupant[]> {
  return handle<Occupant[]>(await fetch(`/api/contracts/occupancy${qs({ date })}`), 'Occupancy could not be loaded')
}

export async function createContract(data: ContractRequest): Promise<Contract> {
  const res = await fetch('/api/contracts', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<Contract>(res, 'Contract could not be created')
}

export async function updateContract(id: number, data: ContractRequest): Promise<Contract> {
  const res = await fetch(`/api/contracts/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<Contract>(res, 'Contract could not be saved')
}

export async function signContract(id: number): Promise<Contract> {
  const res = await fetch(`/api/contracts/${id}/sign`, { method: 'POST', headers: json, body: '{}' })
  return handle<Contract>(res, 'Contract could not be signed')
}

export async function terminateContract(id: number, date: string): Promise<Contract> {
  const res = await fetch(`/api/contracts/${id}/terminate`, {
    method: 'POST', headers: json, body: JSON.stringify({ date }),
  })
  return handle<Contract>(res, 'Contract could not be terminated')
}

export async function cancelContract(id: number): Promise<Contract> {
  const res = await fetch(`/api/contracts/${id}/cancel`, { method: 'POST' })
  return handle<Contract>(res, 'Contract could not be cancelled')
}


export async function getStudent(id: number): Promise<Student> {
  return handle<Student>(await fetch(`/api/students/${id}`), 'Student not found')
}

export async function deleteStudent(id: number): Promise<void> {
  return handle<void>(await fetch(`/api/students/${id}`, { method: 'DELETE' }), 'Student could not be deleted')
}

export async function resetAccount(id: number): Promise<Student> {
  return handle<Student>(await fetch(`/api/students/${id}/reset-account`, { method: 'POST' }), 'Account could not be reset')
}

export async function getContracts(studentId?: number): Promise<Contract[]> {
  const q = studentId ? `?studentId=${studentId}` : ''
  return handle<Contract[]>(await fetch(`/api/contracts${q}`), 'Contracts could not be loaded')
}

export async function transferContract(id: number, roomId: number, date: string): Promise<Contract> {
  const res = await fetch(`/api/contracts/${id}/transfer`, {
    method: 'POST', headers: json, body: JSON.stringify({ roomId, date }),
  })
  return handle<Contract>(res, 'Room change failed')
}

export async function setRoomStatus(
  roomIds: number[], active: boolean, reason: string, date: string
): Promise<RoomStatusResult> {
  const res = await fetch('/api/dorm/rooms/status', {
    method: 'POST', headers: json, body: JSON.stringify({ roomIds, active, reason, date }),
  })
  return handle<RoomStatusResult>(res, 'Room status could not be updated')
}

// ---- Rent installments ----
export async function getInstallments(studentId: number): Promise<Installment[]> {
  return handle<Installment[]>(await fetch(`/api/students/${studentId}/installments`), 'Rent information could not be loaded')
}

export async function payInstallment(id: number, data: PayRequest): Promise<Installment> {
  const res = await fetch(`/api/installments/${id}/pay`, {
    method: 'POST', headers: json, body: JSON.stringify(data),
  })
  return handle<Installment>(res, 'Payment could not be saved')
}

export async function unpayInstallment(id: number): Promise<Installment> {
  const res = await fetch(`/api/installments/${id}/unpay`, { method: 'POST' })
  return handle<Installment>(res, 'Payment could not be undone')
}

// ---- Auth ----
export async function login(email: string, password: string): Promise<SessionUser> {
  const res = await fetch('/api/auth/login', {
    method: 'POST', headers: json, body: JSON.stringify({ email, password }),
  })
  return handle<SessionUser>(res, 'Sign in failed')
}

export async function logout(): Promise<void> {
  await fetch('/api/auth/logout', { method: 'POST' })
}

export async function getSession(): Promise<SessionUser | null> {
  const res = await fetch('/api/auth/me')
  if (res.status === 401) return null
  return handle<SessionUser>(res, 'Session could not be loaded')
}

export async function changePassword(currentPassword: string, newPassword: string): Promise<SessionUser> {
  const res = await fetch('/api/auth/password', {
    method: 'POST', headers: json, body: JSON.stringify({ currentPassword, newPassword }),
  })
  return handle<SessionUser>(res, 'Password could not be changed')
}

// ---- Student portal (/api/me) ----
export async function getMyProfile(): Promise<Student> {
  return handle<Student>(await fetch('/api/me/profile'), 'Profile could not be loaded')
}

export async function getMyContracts(): Promise<MyContract[]> {
  return handle<MyContract[]>(await fetch('/api/me/contracts'), 'Contracts could not be loaded')
}

export async function getMyInstallments(): Promise<Installment[]> {
  return handle<Installment[]>(await fetch('/api/me/installments'), 'Rent information could not be loaded')
}

// ---- Maintenance ----
function qs(params: Record<string, string | number | null | undefined>): string {
  const q = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') q.set(k, String(v))
  })
  const s = q.toString()
  return s ? `?${s}` : ''
}

export async function getMyMaintenance(page: number): Promise<PageResult<MaintenanceItem>> {
  const res = await fetch(`/api/me/maintenance${qs({ page })}`)
  return handle<PageResult<MaintenanceItem>>(res, 'Reports could not be loaded')
}

export async function createMaintenance(data: MaintenanceCreate): Promise<MaintenanceItem> {
  const res = await fetch('/api/me/maintenance', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<MaintenanceItem>(res, 'Report could not be sent')
}

export async function getMaintenance(status: string, page: number): Promise<PageResult<MaintenanceItem>> {
  const res = await fetch(`/api/maintenance${qs({ status, page })}`)
  return handle<PageResult<MaintenanceItem>>(res, 'Reports could not be loaded')
}

export async function setMaintenanceStatus(
  id: number, status: MaintenanceStatus, managerNote: string
): Promise<MaintenanceItem> {
  const res = await fetch(`/api/maintenance/${id}/status`, {
    method: 'POST', headers: json, body: JSON.stringify({ status, managerNote }),
  })
  return handle<MaintenanceItem>(res, 'Status could not be updated')
}

export async function getStudentMaintenance(studentId: number): Promise<MaintenanceItem[]> {
  return handle<MaintenanceItem[]>(
    await fetch(`/api/students/${studentId}/maintenance`), 'Reports could not be loaded')
}



// ---- Room types ----
export async function getRoomTypes(): Promise<RoomType[]> {
  return handle<RoomType[]>(await fetch('/api/room-types'), 'Room types could not be loaded')
}

export async function createRoomType(data: RoomTypeForm): Promise<RoomType> {
  const res = await fetch('/api/room-types', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<RoomType>(res, 'Room type could not be added')
}

export async function updateRoomType(id: number, data: RoomTypeForm): Promise<RoomType> {
  const res = await fetch(`/api/room-types/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<RoomType>(res, 'Room type could not be updated')
}

export async function deleteRoomType(id: number): Promise<void> {
  return handle<void>(await fetch(`/api/room-types/${id}`, { method: 'DELETE' }), 'Room type could not be deleted')
}

// ---- Housing requests & assignment ----
export async function getHousingRequests(status: string): Promise<HousingRequestItem[]> {
  const res = await fetch(`/api/housing-requests${qs({ status, size: 500 })}`)
  return (await handle<PageResult<HousingRequestItem>>(res, 'Requests could not be loaded')).items
}

export async function createHousingRequest(data: HousingForm): Promise<HousingRequestItem> {
  const res = await fetch('/api/housing-requests', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<HousingRequestItem>(res, 'Request could not be saved')
}

export async function updateHousingRequest(id: number, data: HousingForm): Promise<HousingRequestItem> {
  const res = await fetch(`/api/housing-requests/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<HousingRequestItem>(res, 'Request could not be updated')
}

// Student portal: own housing requests (room type and note only)
export async function getMyHousingRequests(): Promise<HousingRequestItem[]> {
  return handle<HousingRequestItem[]>(await fetch('/api/me/housing-requests'), 'Requests could not be loaded')
}

export async function getHousingRoomTypes(): Promise<RoomType[]> {
  return handle<RoomType[]>(await fetch('/api/me/housing-requests/room-types'), 'Room types could not be loaded')
}

export async function sendHousingRequest(data: { startDate: string; endDate: string; roomTypeId: number | null; note: string }): Promise<HousingRequestItem> {
  const res = await fetch('/api/me/housing-requests', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<HousingRequestItem>(res, 'Request could not be sent')
}

export async function cancelHousingRequest(id: number): Promise<void> {
  await handle<HousingRequestItem>(await fetch(`/api/housing-requests/${id}/cancel`, { method: 'POST' }), 'Request could not be cancelled')
}

export async function previewAssignment(data: PreviewRequest): Promise<PreviewResponse> {
  const res = await fetch('/api/assignment/preview', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<PreviewResponse>(res, 'Preview could not be generated')
}

export async function confirmAssignment(items: { requestId: number; roomId: number }[]): Promise<{ created: number }> {
  const res = await fetch('/api/assignment/confirm', {
    method: 'POST', headers: json, body: JSON.stringify({ assignments: items }),
  })
  return handle<{ created: number }>(res, 'Assignment could not be confirmed')
}

// ---- Statistics ----
export async function getDebtReport(filter: DebtFilter): Promise<DebtReport> {
  const res = await fetch(`/api/statistics/debt${qs({ filter })}`)
  return handle<DebtReport>(res, 'Statistics could not be loaded')
}

export async function getStudentCounts(): Promise<StudentCounts> {
  const res = await fetch('/api/statistics/students')
  return handle<StudentCounts>(res, 'Student numbers could not be loaded')
}

// ---- Announcements ----
export async function getAnnouncements(page: number): Promise<PageResult<AnnouncementItem>> {
  return handle<PageResult<AnnouncementItem>>(
    await fetch(`/api/announcements${qs({ page })}`), 'Announcements could not be loaded')
}

export async function createAnnouncement(data: AnnouncementForm): Promise<AnnouncementItem> {
  const res = await fetch('/api/announcements', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<AnnouncementItem>(res, 'Announcement could not be saved')
}

export async function updateAnnouncement(id: number, data: AnnouncementForm): Promise<AnnouncementItem> {
  const res = await fetch(`/api/announcements/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<AnnouncementItem>(res, 'Announcement could not be saved')
}

export async function deleteAnnouncement(id: number): Promise<void> {
  return handle<void>(await fetch(`/api/announcements/${id}`, { method: 'DELETE' }), 'Could not delete')
}

// ---- Info & rules ----
export async function getInfoItems(): Promise<InfoItem[]> {
  return handle<InfoItem[]>(await fetch('/api/info'), 'Information could not be loaded')
}

export async function createInfoItem(data: InfoForm): Promise<InfoItem> {
  const res = await fetch('/api/info', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<InfoItem>(res, 'Could not be saved')
}

export async function updateInfoItem(id: number, data: InfoForm): Promise<InfoItem> {
  const res = await fetch(`/api/info/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<InfoItem>(res, 'Could not be saved')
}

export async function deleteInfoItem(id: number): Promise<void> {
  return handle<void>(await fetch(`/api/info/${id}`, { method: 'DELETE' }), 'Could not delete')
}

// ---- Bedding dates ----
export async function getBedding(when: string, page: number): Promise<PageResult<BeddingItem>> {
  return handle<PageResult<BeddingItem>>(
    await fetch(`/api/bedding${qs({ when, page })}`), 'Bedding dates could not be loaded')
}

export async function createBedding(data: BeddingForm): Promise<BeddingItem> {
  const res = await fetch('/api/bedding', { method: 'POST', headers: json, body: JSON.stringify(data) })
  return handle<BeddingItem>(res, 'Could not be saved')
}

export async function updateBedding(id: number, data: BeddingForm): Promise<BeddingItem> {
  const res = await fetch(`/api/bedding/${id}`, { method: 'PUT', headers: json, body: JSON.stringify(data) })
  return handle<BeddingItem>(res, 'Could not be saved')
}

export async function deleteBedding(id: number): Promise<void> {
  return handle<void>(await fetch(`/api/bedding/${id}`, { method: 'DELETE' }), 'Could not delete')
}

// ---- Student: content ----
export async function getMyAnnouncements(): Promise<StudentAnnouncement[]> {
  return handle<StudentAnnouncement[]>(await fetch('/api/me/announcements'), 'Announcements could not be loaded')
}

export async function getMyInfo(): Promise<InfoItem[]> {
  return handle<InfoItem[]>(await fetch('/api/me/info'), 'Information could not be loaded')
}

export async function getMyBedding(): Promise<StudentBeddingItem[]> {
  return handle<StudentBeddingItem[]>(await fetch('/api/me/bedding'), 'Bedding dates could not be loaded')
}

