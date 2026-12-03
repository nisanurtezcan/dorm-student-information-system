export interface Room {
  id: number
  roomNumber: string
  floorNo: number
  capacity: number
  active: boolean
  inactiveReason: string | null
  roomTypeId: number
  roomTypeName: string
}

export interface Building {
  id: number
  name: string
  floorCount: number
  rooms: Room[]
}

export interface Dorm {
  id: number
  name: string
  buildings: Building[]
}

export interface RoomStatusResult {
  changed: number
  affectedContracts: number
}

export type Gender = 'MALE' | 'FEMALE'
export type StudentStatus = 'PROSPECT' | 'ACTIVE' | 'FORMER'
export type AccountStatus = 'NOT_INVITED' | 'INVITED' | 'ACTIVE'

export interface Student {
  id: number
  firstName: string
  lastName: string
  email: string
  phone: string | null
  address: string | null
  studentNo: string | null
  gender: Gender | null
  status: StudentStatus
  accountStatus: AccountStatus
  warning?: string | null // set after a save that needs attention (e.g. gender conflict in a room)
}

export interface StudentRequest {
  firstName: string
  lastName: string
  email: string
  phone: string
  address: string
  studentNo: string
  gender: Gender | null
}

export interface ImportError {
  row: number
  message: string
}

export interface ImportResult {
  totalRows: number
  created: number
  studentIds: number[]
  errors: ImportError[]
}

export interface InviteFailure {
  studentId: number
  name: string
  message: string
}

export interface InviteResult {
  sent: number
  failures: InviteFailure[]
}

export interface InviteInfo {
  email: string
  fullName: string
}

export type ContractStatus =
  'DRAFT' | 'ACTIVE' | 'COMPLETED' | 'TERMINATED' | 'TRANSFERRED' | 'CANCELLED'

export interface Contract {
  id: number
  studentId: number
  studentName: string
  studentGender: Gender | null
  roomId: number
  roomLabel: string
  buildingName: string
  floorNo: number
  capacity: number
  roomActive: boolean
  occupancyLevel: number
  startDate: string
  endDate: string
  monthlyRent: number
  depositAmount: number
  status: ContractStatus
  signedDate: string | null
  terminatedAt: string | null
  transferredFromId: number | null
  roomTypeName: string
  mixedGender: boolean
  roommates: Roommate[]
}

export type PaymentState = 'PAID' | 'PENDING' | 'OVERDUE' | 'CANCELLED'
export type PaymentMethod = 'CASH' | 'CARD' | 'BANK_TRANSFER' | 'POST_OFFICE'

export interface Installment {
  id: number
  contractId: number
  roomLabel: string
  periodStart: string
  periodEnd: string
  dueDate: string
  amount: number
  state: PaymentState
  paidAt: string | null
  paidBy: string | null
  method: PaymentMethod | null
  note: string | null
  receivedBy: string | null
}

export interface PayRequest {
  paidBy: string
  method: PaymentMethod
  paidAt: string
  note: string
}

export type Role = 'MANAGER' | 'STUDENT'

export interface SessionUser {
  userId: number
  email: string
  role: Role
  displayName: string
}

export interface MyContract {
  contract: Contract
  roommates: string[]
}

export type MaintenanceStatus = 'PROCESSING' | 'FIXED'

export interface MaintenanceItem {
  id: number
  studentId: number
  studentName: string
  roomLabel: string | null
  location: string | null
  description: string
  status: MaintenanceStatus
  managerNote: string | null
  createdAt: string
  fixedAt: string | null
}

export interface MaintenanceCreate {
  location: string
  description: string
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export type RequestStatus = 'PENDING' | 'ASSIGNED' | 'CANCELLED'

export interface PreviewRequest {
  requestIds: number[]
  buildingIds: number[]
  floorNos: number[]
}

export interface UnplacedItem {
  requestId: number
  studentName: string
  reason: string
}

export interface PreviewResponse {
  placements: PlacementItem[]
  unplaced: UnplacedItem[]
  warnings: string[]
}

export interface Roommate {
  studentId: number
  name: string
  gender: Gender | null
  startDate: string
  endDate: string
}

export interface PriceTier {
  occupants: number
  monthlyPrice: number
  deposit: number
}

export interface RoomType {
  id: number
  name: string
  capacity: number
  description: string | null
  prices: PriceTier[]
  roomCount: number
}

export interface RoomTypeForm {
  name: string
  capacity: number
  description: string
  prices: PriceTier[]
}

export interface ContractRequest {
  studentId: number
  roomId: number
  startDate: string
  endDate: string
  occupancyLevel: number | null
  monthlyRent: number
  depositAmount: number
  allowMixedGender: boolean
}

export interface AvailableRoom {
  roomId: number
  label: string
  buildingName: string
  floorNo: number
  capacity: number
  freeBeds: number
  roomTypeName: string
  level: number
  monthlyPrice: number
  deposit: number
  mixed: boolean
}

export interface Occupant {
  contractId: number
  roomId: number
  studentId: number
  studentName: string
  status: ContractStatus
  level: number
}

export interface HousingRequestItem {
  id: number
  studentId: number
  studentName: string
  gender: Gender | null
  startDate: string
  endDate: string
  roomTypeId: number | null
  roomTypeName: string | null
  occupancyLevel: number | null
  roommateIds: number[]
  roommateNames: string[]
  note: string | null
  status: RequestStatus
  contractId: number | null
  createdAt: string
  createdByStudent: boolean
}

export interface HousingForm {
  studentId: number
  startDate: string
  endDate: string
  roomTypeId: number | null
  occupancyLevel: number | null
  roommateStudentIds: number[]
  note: string
}

export interface PlacementItem {
  requestId: number
  studentId: number
  studentName: string
  roomId: number
  roomLabel: string
  buildingName: string
  floorNo: number
  roomTypeName: string
  level: number
  startDate: string
  endDate: string
  monthlyRent: number
  depositAmount: number
  unitNo: number
}

export type DebtFilter = 'ALL' | 'ONE_MONTH' | 'TWO_MONTHS' | 'OVER_TWO_MONTHS'

export interface DebtorRow {
  studentId: number
  name: string
  studentNo: string | null
  phone: string | null
  email: string
  status: StudentStatus
  monthsOverdue: number
  totalDebt: number
  oldestDueDate: string
  daysOverdue: number
}

export interface DebtBucket {
  students: number
  amount: number
}

export interface DebtSummary {
  total: DebtBucket
  oneMonth: DebtBucket
  twoMonths: DebtBucket
  overTwoMonths: DebtBucket
}

export interface DebtReport {
  summary: DebtSummary
  debtors: DebtorRow[]
}

export interface GenderCount {
  total: number
  female: number
  male: number
  genderNotSet: number
}

export interface StudentCounts {
  all: GenderCount
  active: GenderCount
  prospect: GenderCount
  former: GenderCount
}

export interface AnnouncementItem {
  id: number
  title: string
  body: string
  createdAt: string
  updatedAt: string
  createdBy: string | null
}

export interface AnnouncementForm {
  title: string
  body: string
}

export interface StudentAnnouncement {
  id: number
  title: string
  body: string
  createdAt: string
}

export interface InfoItem {
  id: number
  title: string
  body: string
  updatedAt: string
}

export interface InfoForm {
  title: string
  body: string
}

export interface BeddingItem {
  id: number
  date: string
  note: string | null
}

export interface BeddingForm {
  date: string
  note: string
}

export interface StudentBeddingItem {
  date: string
  note: string | null
}
