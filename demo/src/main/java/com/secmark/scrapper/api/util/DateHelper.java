package com.secmark.scrapper.api.util;

import java.sql.Timestamp;
import java.text.Format;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;
/**
 * Utility class to assist in all the date related functionality of advanced scheduler, this class
 * was a necessary addition as date manipulation code happened nearly everywhere
 */
public final class DateHelper {
	// Utility class, do not instantiate
	private DateHelper() {
	}
	
	public static String formatedDateNotification(Date date,String locale) {
		if (date != null) {
			String strDate;
			Format formatter;
			formatter = new SimpleDateFormat("dd-MM-yy HH:mm"); 
			strDate = formatter.format(date); 
			return strDate;
		} else {
			return "";
		}
	}
	
	public static String formatedDateNotification(Date date) {
		if (date != null) {
			String strDate;
			Format formatter;
			formatter = new SimpleDateFormat("dd-MM-yy HH:mm"); 
			strDate = formatter.format(date); 
			return strDate;
		} else {
			return "";
		}
	}
	
	/**
	 * The method takes Date as a parameter and returns its String representation in ISO8601 format.
	 * @param date The date to be formated to ISO8601 pattern.
	 * @return String representation of the date in ISO8601 format.
	 */
	public static String getISO8601Date(Date date) {
		return getFormattedDateString(date, ISO_8601_DATE_TIME_FORMAT);
	}

	/**
	 * Converts a date to a string suitable for inclusion in an SQL query
	 *
	 * @param date the date to be converted
	 * @return A string representation of the date in SQL format
	 */
	public static String getSQLDateString(Date date) {
		return "{d'" + getFormattedDateString(date, ISO_8601_DATE_FORMAT) + "'}";
	}

	public static long calculdateDateDiffrenceInDays(Date date1, Date date2) {
		Calendar calendar1 = Calendar.getInstance();
		Calendar calendar2 = Calendar.getInstance();
		calendar1.setTimeZone(TimeZone.getDefault());
		calendar2.setTimeZone(TimeZone.getDefault());
		
		calendar1.setTime(date1);
		calendar2.setTime(date2);
		long milliseconds1 = calendar1.getTimeInMillis();
		long milliseconds2 = calendar2.getTimeInMillis();
		long diff = milliseconds2 - milliseconds1;
		/*long diffSeconds = diff / 1000;
		long diffMinutes = diff / (60 * 1000);
		long diffHours = diff / (60 * 60 * 1000);*/
		long diffDays = diff / (24 * 60 * 60 * 1000);
		/*System.out.println("\nThe Date Different Example");
		System.out.println("Time in milliseconds: " + diff + " milliseconds.");
		System.out.println("Time in seconds: " + diffSeconds + " seconds.");
		System.out.println("Time in minutes: " + diffMinutes + " minutes.");
		System.out.println("Time in hours: " + diffHours + " hours.");*/
		//System.out.println("Difference in days: " + diffDays + " days.");
		return diffDays;
	}
	
	public static long calculdateDateDiffrenceInHours(Date date1, Date date2) {
		Calendar calendar1 = Calendar.getInstance();
		Calendar calendar2 = Calendar.getInstance();
		calendar1.setTimeZone(TimeZone.getDefault());
		calendar2.setTimeZone(TimeZone.getDefault());
		
		calendar1.setTime(date1);
		calendar2.setTime(date2);
		long milliseconds1 = calendar1.getTimeInMillis();
		long milliseconds2 = calendar2.getTimeInMillis();
		long diff = milliseconds2 - milliseconds1;
		long diffHours = diff / (60 * 60 * 1000);
		return diffHours;
	}
	
	public static long calculdateDateDiffrenceInMinutes(Date date1, Date date2) {
		Calendar calendar1 = Calendar.getInstance();
		Calendar calendar2 = Calendar.getInstance();
		calendar1.setTimeZone(TimeZone.getDefault());
		calendar2.setTimeZone(TimeZone.getDefault());
		
		calendar1.setTime(date1);
		calendar2.setTime(date2);
		long milliseconds1 = calendar1.getTimeInMillis();
		long milliseconds2 = calendar2.getTimeInMillis();
		long diff = milliseconds2 - milliseconds1;
		long diffMinutes = diff / (60 * 1000);
		return diffMinutes;
	}
	
	public static void main(String[] args) {
		Calendar cl1=Calendar.getInstance();
		cl1.set(Calendar.DAY_OF_MONTH, 21);
		cl1.set(Calendar.YEAR, 2012);
		cl1.set(Calendar.MONTH, 2);
		cl1.set(Calendar.HOUR, 23);
		cl1.set(Calendar.MINUTE, 01);
		cl1.set(Calendar.SECOND, 00);
		
		Calendar cl=Calendar.getInstance();
		cl.set(Calendar.DATE, 31);
		cl.set(Calendar.YEAR, 2012);
		cl.set(Calendar.MONTH, 2);
		cl.set(Calendar.HOUR, 00);
		cl.set(Calendar.MINUTE, 00);
		cl.set(Calendar.SECOND, 00);
		System.out.println(cl1.getTime());
		System.out.println(cl.getTime());
		System.out.println(DateHelper.calculdateDateDiffrenceInDays(cl1.getTime(), cl.getTime()));
	}

	/**
	 * Converts a string with a specified format into a string suitable for an SQL query
	 *
	 * @param date A string representation of a date
	 * @param format the format the date is currently in
	 * @return A string representation of the date in SQL format
	 * @throws ParseException if the provided date is unparseable
	 */
	public static String getSQLDateString(String date, String format) throws ParseException {
		Date d = getDateFromString(date, format);
		return getSQLDateString(d);
	}

	/**
	 * Returns an sql date given a date as a string and the format of that date
	 * @param date the date to parse and return an sql date for
	 * @param format the format of the date in the string
	 * @return an sql date created from the given date string
	 * @throws ParseException if the date could not be parsed
	 */
	public static java.sql.Date getSQLDate(String date, String format) throws ParseException {
		Date d = getDateFromString(date, format);
		return getSQLDate(d);
	}

	/**
	 * This method returns a formatted date string foramtted by the given format
	 * @param date a date to retrieve a formatted string for
	 * @param format how to format the date
	 * @return a formatted string version of the given date
	 */
	public static String getFormattedDateString(Date date, String format) {
		SimpleDateFormat sdf = new SimpleDateFormat(format);
		if (date != null) {
			return sdf.format(date);
		} else {
			return null;
		}
	}

	/**
	 * Checks if this time range crosses midnight, if the end time is at midnight, that is not crossing.
	 * @param startDate the start date time
	 * @param endDate the end date time
	 */
	public static boolean checkCrossesMidnight(Date startDate, Date endDate) {
		Calendar cal = Calendar.getInstance();
		cal.setTime(startDate);
		int dayOfStart = cal.get(Calendar.DAY_OF_MONTH);
		cal.setTime(endDate);
		return dayOfStart != cal.get(Calendar.DAY_OF_MONTH)
				&& !(cal.get(Calendar.HOUR_OF_DAY) == 0 && cal.get(Calendar.MINUTE) == 0);
	}

	/**
	 * Converts a java util date to a java sql date
	 * @param date the date to be converted
	 * @return java sql date
	 */
	public static java.sql.Date getSQLDate(Date date) {
		return new java.sql.Date(date.getTime());
	}

	/**
	 * Converts a java util date to a java sql timestamp
	 * @param date the date to be converted
	 * @return java sql timestamp
	 */
	public static Timestamp getSQLTimeStamp(Date date) {
		return new Timestamp(date.getTime());
	}

	/**
	 * Given a string that represents a date, a time, or a date/time, and the format of the data,
	 * returns a Date object that represents the String.
	 * @param dateString a string that holds date and or time information
	 * @param format the format of the data
	 * @return a date representing the given string
	 * @throws ParseException if there was an issue parsing the date/time
	 */
	public static Date getDateFromString(String dateString, String format) throws ParseException {
		SimpleDateFormat sdf = new SimpleDateFormat(format);
		return sdf.parse(dateString);
	}

	/**
	 * Returns a fully constructed date object encompassing the data stored in the dateString and timeString
	 * @param dateString a string representing the date
	 * @param timeString a string representing the time
	 * @param dateFormat the format the date is in
	 * @param timeFormat the format the time is in
	 * @return a date object that contains all data store in the strings
	 * @throws ParseException if the date or time could not be parsed
	 */
	public static Date getDateTimeFromStrings(String dateString, String timeString, String dateFormat, String timeFormat)
			throws ParseException {
		return getDateFromString(dateString + timeString, dateFormat + timeFormat);
	}

	/**
	 * Returns the week day the date string would fall on
	 * @param dateString a string representing a date
	 * @return the integer representation of the day of the week the date falls on
	 * @throws ParseException if the date could not be parsed
	 */
	public static int getWeekDay(String dateString) throws ParseException {
		Date date = getDateFromString(dateString, US_DATE_FORMAT);
		return getWeekDay(date);
	}

	/**
	 * Returns the week day for a particular date
	 * @param date the date to get the week day for
	 * @return an integer representing the week day
	 */
	public static int getWeekDay(Date date) {
		Calendar calendar = Calendar.getInstance();
		calendar.setTime(date);
		return calendar.get(Calendar.DAY_OF_WEEK);
	}

	/**
	 * Adds a specified number of days to a date
	 * @param date the date to add days to
	 * @param daysToAdd the number of days to add;
	 * @return a new date that is the old date plus a number of days
	 */
	public static Date addDaysToDate(Date date, int daysToAdd) {
		Calendar cal = Calendar.getInstance();
		return addDaysToDate(date, daysToAdd, cal);
	}

	/**
	 * Adds a specified number of days to a date using the given calendar for performance
	 * @param date the date to add days to
	 * @param daysToAdd the number of days to add
	 * @param cal a calendar to use in the operation
	 * @return a new date that is the old date plus the number of days
	 */
	public static Date addDaysToDate(Date date, int daysToAdd, Calendar cal) {
		cal.setTime(date);
		cal.add(Calendar.DAY_OF_MONTH, daysToAdd);
		return cal.getTime();
	}

	/**
	 * Returns whether the first date is before or the same time as the second date
	 * @param dateOne a date
	 * @param dateTwo another date
	 * @return if the first date is before or the same time as the second date
	 */
	public static boolean lessThanOrEqual(Date dateOne, Date dateTwo) {
		return dateOne.compareTo(dateTwo) <= 0;
	}

	/**
	 * Returns whether the first date is after or the same time as the second date
	 * @param dateOne a date
	 * @param dateTwo another date
	 * @return if the first date is after or the same time as the second date
	 */
	public static boolean greaterThanOrEqual(Date dateOne, Date dateTwo) {
		return dateOne.compareTo(dateTwo) >= 0;
	}

	/**
	 * Returns whether the first date is before the second date
	 * @param dateOne a date
	 * @param dateTwo another date
	 * @return if the first date is before the second date
	 */
	public static boolean lessThan(Date dateOne, Date dateTwo) {
		return dateOne.compareTo(dateTwo) < 0;
	}

	/**
	 * Returns whether the first date is after the second date
	 * @param dateOne a date
	 * @param dateTwo another date
	 * @return if the first date is after or second date
	 */
	public static boolean greaterThan(Date dateOne, Date dateTwo) {
		return dateOne.compareTo(dateTwo) > 0;
	}

	/**
	 * Computes and returns a string representation of the actual time from
	 * schedule date and job time stored in database.
	 * @param schForDt Schedule Date
	 * @param jobTime Job time
	 * @return Computed job time.
	 */
	public static String getJobTime(Date schForDt, Date jobTime) {
		if (schForDt != null && jobTime != null) {
			Date realDate = combineDateAndTime(schForDt, jobTime);
			return getISO8601Date(realDate);
		}
		return EMPTY_STRING;
	}

	/**
	 * Combines a dateString and a timeString containing date related information into a single date object
	 * @param dateString the date
	 * @param timeWithDateString the time, with some information related to date
	 * @param dateFormat the format of the date information, both in the date string, and the time string
	 * @param timeFormat the format of the time
	 * @return a date object that combines the data in the two strings
	 * @throws ParseException if a parse exception occurs
	 */
	public static Date combineDateAndTime(String dateString, String timeWithDateString, String dateFormat,
			String timeFormat) throws ParseException {
		Calendar cal = Calendar.getInstance();
		return combineDateAndTime(dateString, timeWithDateString, dateFormat, timeFormat, cal);
	}

	/**
	 * Combines a dateString and a timeString containing date related information into a single date object
	 * using the given calander
	 * @param dateString the date
	 * @param timeWithDateString the time, with some information related to date
	 * @param dateFormat the format of the date information, both in the date string, and the time string
	 * @param timeFormat the format of the time
	 * @param cal the calendar to use when combining the date and time
	 * @return a date object that combines the data in the two strings
	 * @throws ParseException if a parse exception occurs
	 */
	public static Date combineDateAndTime(String dateString, String timeWithDateString, String dateFormat,
			String timeFormat, Calendar cal) throws ParseException {
		Date timeWithDate = getDateFromString(timeWithDateString, dateFormat + " " + timeFormat);
		Date date = getDateFromString(dateString, dateFormat);
		return combineDateAndTime(date, timeWithDate, cal);
	}

	/**
	 * Returns a single date that encompasses the information stored in the date
	 * and the timestamp, this is necessary because advanced scheduler stores the date
	 * and time seperately.  Receives a calendar object for a possible performance enhancement.
	 * @param date a date object used to store ONLY the date
	 * @param time a timestamp used to store ONLY the time (and a little bit of info about what day this time occurs on DOH!)
	 * @param cal calendar object to use when combining date and time
	 * @return a date object that holds the date and time represented by the two objects passed in
	 */
	public static Date combineDateAndTime(Date date, Date time, Calendar cal) {
		cal.setTime(time);
		int hour = cal.get(Calendar.HOUR_OF_DAY);
		int minute = cal.get(Calendar.MINUTE);
		int second = cal.get(Calendar.SECOND);
		int addVal = getDaysToAdd(cal);
		cal.setTime(date);
		cal.add(Calendar.DAY_OF_MONTH, addVal);
		cal.set(Calendar.HOUR, hour);
		cal.set(Calendar.MINUTE, minute);
		cal.set(Calendar.SECOND, second);
		return cal.getTime();
	}

	/**
	 * Determines if a day should be added to the date based on the date
	 * stored with a time, necessary due to the strange way advanced scheduler handles
	 * dates and times
	 * @param cal the calendar holding the time w/date information
	 * @return the number of days to add
	 */
	public static int getDaysToAdd(Calendar cal) {
		if (cal.get(Calendar.YEAR) == YEAR_1900 && cal.get(Calendar.MONTH) == Calendar.JANUARY
				&& cal.get(Calendar.DAY_OF_MONTH) == 2) {
			return 1;
		}
		return 0;
	}

	/**
	 * Returns a single date that encompasses the information stored in the date
	 * and the timestamp, this is necessary because advanced scheduler stores the date
	 * and time seperately.
	 * @param date a date object used to store ONLY the date
	 * @param time a timestamp used to store ONLY the time (and a little bit of info about what day this time occurs on DOH!)
	 * @return a date object that holds the date and time represented by the two objects passed in
	 */
	public static Date combineDateAndTime(Date date, Date time) {
		Calendar cal = Calendar.getInstance();
		return combineDateAndTime(date, time, cal);
	}

	/**
	 * Static method for determining if two sets of date time ranges overlap, considers cases
	 * where a start date of one date is equal to the end date of another an overlap.
	 * @param start1 first date time ranges start
	 * @param end1 first date time ranges end
	 * @param start2 second date time ranges start
	 * @param end2 second date time ranges end
	 * @return true if there is an overlap
	 */
	public static boolean overlapsInclusive(Date start1, Date end1, Date start2, Date end2) {
		boolean overlaps = surroundsInclusive(start1, end1, start2);
		overlaps = overlaps || surroundsInclusive(start1, end1, end2);
		overlaps = overlaps || surroundsInclusive(start2, end2, start1);
		overlaps = overlaps || surroundsInclusive(start2, end2, end1);
		return overlaps;
	}

	/**
	 * Static method for determining if two sets of date time ranges overlap, considers cases
	 * where a start date of one date is equal to the end date of another not an overlap.
	 * @param start1 first date time ranges start
	 * @param end1 first date time ranges end
	 * @param start2 second date time ranges start
	 * @param end2 second date time ranges end
	 * @return true if there is an overlap
	 */
	public static boolean overlapsExclusive(Date start1, Date end1, Date start2, Date end2) {
		boolean overlaps = surroundsExclusive(start1, end1, start2);
		overlaps = overlaps || surroundsExclusive(start1, end1, end2);
		overlaps = overlaps || surroundsExclusive(start2, end2, start1);
		overlaps = overlaps || surroundsExclusive(start2, end2, end1);
		return overlaps;
	}

	/**
	 * Determines if a date/time is contained within the specified start and end date/time,
	 * considers the case where the date lands on either the start or end date an overlap
	 * @param start start time of a range
	 * @param end end time of a range
	 * @param d date/time to check if surrounded
	 * @return true if the date/time is contained within the specified start and end date/time
	 */
	public static boolean surroundsInclusive(Date start, Date end, Date d) {
		return lessThanOrEqual(start, d) && greaterThanOrEqual(end, d);
	}

	/**
	 * Determines if a date/time is contained within the specified start and end date/time,
	 * considers the case where the date lands on either the start or end date not an overlap
	 * @param start start time of a range
	 * @param end end time of a range
	 * @param d date/time to check if surrounded
	 * @return true if the date/time is contained within the specified start and end date/time
	 */
	public static boolean surroundsExclusive(Date start, Date end, Date d) {
		return lessThan(start, d) && greaterThan(end, d);
	}

	/**
	 * Returns the current time as a date object
	 * @return the current time as a date object
	 */
	public static Date getCurrentTime() {
		return new Date();
	}

	/**
	 * Returns the current time as an sql.Date object (suitable for preparedStatement.setDate)
	 *
	 * @return the current time as an sql.Date
	 */
	public static java.sql.Date getCurrentSQLDate() {
		return getSQLDate(new Date());
	}

	// Iso 8601 date/time format
	public static final String ISO_8601_DATE_TIME_FORMAT = "yyyy-MM-dd'T'HH:mm";
	// Iso 8601 date/time format without the 'T'
	public static final String ISO_8601_DATE_TIME_FORMAT_SIMPLE = "yyyy-MM-dd HH:mm";
	// Iso 8601 date format
	public static final String ISO_8601_DATE_FORMAT = "yyyy-MM-dd";
	// The standard way of formatting time with seconds
	public static final String REGULAR_TIME_FORMAT = "HH:mm:ss";
	// Standard formatting of time without seconds
	public static final String REGULAR_TIME_FORMAT_WITHOUT_SECONDS = "HH:mm";
	// Standard US representation of a date
	public static final String US_DATE_FORMAT = "MM/dd/yyyy";
	// Standard US representation of date and time with seconds
	public static final String US_DATE_TIME_FORMAT = US_DATE_FORMAT + " " + REGULAR_TIME_FORMAT;
	// Standard US representation of date and time without seconds
	public static final String US_DATE_TIME_FORMAT_WITHOUT_SECONDS = US_DATE_FORMAT + " "
			+ REGULAR_TIME_FORMAT_WITHOUT_SECONDS;
	// The days of the week as a string array
	public static final String[] DAYS_OF_THE_WEEK = { "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday",
			"Saturday" };
	// The empty string
	public static final String EMPTY_STRING = "";
	// The year 1900
	public static final int YEAR_1900 = 1900;
	// The year 1900 as a string
	public static final String YEAR_1900_STRING = "1900";
	// First day string, holds what is usually considered the day a schedule
	// falls on in advanced scheduler
	public static final String FIRST_DAY_STRING = "01/01/1900";
	// Second day string, holds what is considered the following day that a
	// schedule can cross over into.
	public static final String SECOND_DAY_STRING = "01/02/1900";
	// The END OF TIME
	public static final String END_OF_TIME_STRING = "12/31/3000";
	// Midnight tomorrow
	public static final String MIDNIGHT_TOMORROW = "01/02/1900 00:00";
}
