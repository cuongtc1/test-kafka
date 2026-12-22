// A burst of enrollments, to watch consumers share the work (docs/scaling-drill.md). Needs the services, no library.
//
//   node infra/load/enroll-burst.mjs spread     6 new students over three courses, one course per partition
//   node infra/load/enroll-burst.mjs hot        6 new students in one course, so on one partition
//   node infra/load/enroll-burst.mjs spread 12  another number of students

const USER_SERVICE = "http://localhost:8081"
const ENROLLMENT_SERVICE = "http://localhost:8083"

// Seed courses. The key of eduflow.course.events is the course id, and each of these lands on another partition.
const COURSES = [
	{ partition: 0, title: "Java Fundamentals", id: "00000000-0000-7000-8000-000000000201" },
	{ partition: 1, title: "SQL and PostgreSQL", id: "00000000-0000-7000-8000-000000000204" },
	{ partition: 2, title: "Data Analysis with Python", id: "00000000-0000-7000-8000-000000000205" },
]
const HOT_COURSE = COURSES[1]
const TIMEOUT_MS = 180_000

const [mode = "spread", count = "6"] = process.argv.slice(2)
const size = Number(count)
if (!["spread", "hot"].includes(mode) || !Number.isInteger(size) || size < 1) {
	console.error("Usage: node infra/load/enroll-burst.mjs [spread|hot] [number of students]")
	process.exit(1)
}

async function call(method, url, token, body) {
	const response = await fetch(url, {
		method,
		headers: { "content-type": "application/json", ...(token && { authorization: `Bearer ${token}` }) },
		body: body && JSON.stringify(body),
	})
	const text = await response.text()
	if (!response.ok) {
		throw new Error(`${method} ${url} answered ${response.status}: ${text}`)
	}
	return text ? JSON.parse(text) : null
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

async function newStudent(run, number) {
	const email = `load-${run}-${number}@eduflow.local`
	const password = "Passw0rd!"
	await call("POST", `${USER_SERVICE}/api/auth/register`, null, { fullName: `Load Test ${number}`, email, password })
	const login = await call("POST", `${USER_SERVICE}/api/auth/login`, null, { email, password })
	return { number, token: login.accessToken }
}

async function enroll(student, course, start) {
	await call("POST", `${ENROLLMENT_SERVICE}/api/enrollments`, student.token, { courseId: course.id })
	while (Date.now() - start < TIMEOUT_MS) {
		const [enrollment] = await call("GET", `${ENROLLMENT_SERVICE}/api/enrollments/mine`, student.token)
		if (enrollment.status !== "PENDING") {
			const seconds = ((Date.now() - start) / 1000).toFixed(1).padStart(5)
			const reason = enrollment.reasonCode ? ` (${enrollment.reasonCode})` : ""
			console.log(`${seconds} s  p${course.partition}  ${course.title}: ${enrollment.status}${reason}`)
			return
		}
		await sleep(250)
	}
	throw new Error(`Student ${student.number} is still waiting after ${TIMEOUT_MS / 1000} s`)
}

const run = Date.now().toString(36)
const students = await Promise.all(Array.from({ length: size }, (_, index) => newStudent(run, index + 1)))
console.log(`${size} students enroll at the same time (${mode})`)
const start = Date.now()
await Promise.all(
	students.map((student, index) =>
		enroll(student, mode === "hot" ? HOT_COURSE : COURSES[index % COURSES.length], start),
	),
)
console.log(`All done after ${((Date.now() - start) / 1000).toFixed(1)} s`)
