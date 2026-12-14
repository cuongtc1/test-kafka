import { describe, expect, it } from "vitest"
import type { AdminCourse } from "@/courses/types"
import { EMPTY_FORM, formFromCourse, toRequest, validateCourseForm, type CourseForm } from "./courseForm"

const VALID: CourseForm = {
	topicId: "t1",
	title: " Clean Code ",
	description: "Readable, testable code.",
	instructor: "Minh Pham",
	price: "1500000",
	totalSeats: "20",
	startsOn: "2027-05-03",
	endsOn: "2027-06-14",
}

describe("validateCourseForm", () => {
	it("accepts a complete form", () => {
		expect(validateCourseForm(VALID)).toEqual({})
	})

	it("requires every field", () => {
		expect(Object.keys(validateCourseForm(EMPTY_FORM)).sort()).toEqual(Object.keys(EMPTY_FORM).sort())
	})

	it("wants a whole, non-negative VND price of at most 12 digits", () => {
		expect(validateCourseForm({ ...VALID, price: "-5" }).price).toBe("Must not be negative.")
		for (const price of ["1.5", "1,500,000", "abc", "1234567890123"]) {
			expect(validateCourseForm({ ...VALID, price }).price, price).toBe(
				"Must be a whole amount in VND, at most 12 digits.",
			)
		}
		expect(validateCourseForm({ ...VALID, price: "0" })).toEqual({})
	})

	it("wants at least one seat", () => {
		for (const totalSeats of ["0", "-1", "2.5"]) {
			expect(validateCourseForm({ ...VALID, totalSeats }).totalSeats, totalSeats).toBe("Must be at least 1.")
		}
	})

	it("refuses an end before the start, but allows a one-day course", () => {
		expect(validateCourseForm({ ...VALID, endsOn: "2027-05-02" }).endsOn).toBe(
			"The end date must not be before the start date.",
		)
		expect(validateCourseForm({ ...VALID, endsOn: "2027-05-03" })).toEqual({})
	})
})

describe("course form conversions", () => {
	it("trims texts and turns numbers into numbers", () => {
		expect(toRequest(VALID)).toEqual({
			topicId: "t1",
			title: "Clean Code",
			description: "Readable, testable code.",
			instructor: "Minh Pham",
			price: 1500000,
			totalSeats: 20,
			startsOn: "2027-05-03",
			endsOn: "2027-06-14",
		})
	})

	it("fills the form from a course", () => {
		const course = { ...toRequest(VALID), price: 900000, totalSeats: 12 } as unknown as AdminCourse
		expect(formFromCourse(course)).toMatchObject({ title: "Clean Code", price: "900000", totalSeats: "12" })
	})
})
