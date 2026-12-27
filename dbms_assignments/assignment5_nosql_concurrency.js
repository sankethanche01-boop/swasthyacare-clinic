// ==============================================================================
// DBMS ASSIGNMENT 5 — Q5: MongoDB (NoSQL) Document Modeling & Aggregation
// Compatible with: mongosh
// Usage: mongosh --file dbms_assignments/assignment5_nosql_concurrency.js
// Database: clinic_nosql   |   Collection: appointments
// ==============================================================================

const clinicDb = db.getSiblingDB('clinic_nosql');

// Clean start so the script can be re-run cleanly for lab screenshots
clinicDb.appointments.drop();

print('=== Q5(a): insertMany (6 documents; #6 includes extra flexible-schema fields) ===');

clinicDb.appointments.insertMany([
  {
    appointment_id: 1,
    doctor_id: 1,
    doctor_name: 'Dr. Rajesh Kulkarni',
    specialty: 'Orthopedics',
    room_number: 'G-102',
    consultation_fee: 700,
    start_time: ISODate('2026-12-20T10:00:00Z'),
    status: 'COMPLETED',
    reason: 'Right knee stiffness after morning jogging',
    patient: {
      patient_id: 1,
      name: 'Rahul Verma',
      email: 'rahul.verma@example.in',
      city: 'Bengaluru',
      phones: ['+91-9845011101', '+91-9900111101']
    },
    prescribed_medicines: [
      { medicine_name: 'Ibuprofen', strength: '400 mg', dosage: 'Twice daily', duration_days: 5 },
      { medicine_name: 'Pantoprazole', strength: '40 mg', dosage: 'Once before breakfast', duration_days: 5 }
    ]
  },
  {
    appointment_id: 2,
    doctor_id: 2,
    doctor_name: 'Dr. Ananya Sharma',
    specialty: 'Dermatology',
    room_number: 'F-204',
    consultation_fee: 650,
    start_time: ISODate('2026-12-22T11:00:00Z'),
    status: 'COMPLETED',
    reason: 'Persistent dry rash on forearms',
    patient: {
      patient_id: 3,
      name: 'Aarav Mehta',
      email: 'aarav.mehta@example.in',
      city: 'Ahmedabad',
      phones: ['+91-9825033303']
    },
    prescribed_medicines: [
      { medicine_name: 'Mupirocin Ointment', strength: '2% w/w', dosage: 'Twice daily', duration_days: 7 },
      { medicine_name: 'Cetirizine', strength: '10 mg', dosage: 'At bedtime', duration_days: 7 }
    ]
  },
  {
    appointment_id: 3,
    doctor_id: 3,
    doctor_name: 'Dr. Vikram Patel',
    specialty: 'General Medicine (Physician)',
    room_number: 'G-105',
    consultation_fee: 450,
    start_time: ISODate('2026-12-26T09:40:00Z'),
    status: 'BOOKED',
    reason: 'Seasonal fever and fatigue',
    patient: {
      patient_id: 2,
      name: 'Priya Deshpande',
      email: 'priya.deshpande@example.in',
      city: 'Pune',
      phones: ['+91-9822022202']
    },
    prescribed_medicines: [
      { medicine_name: 'Paracetamol', strength: '500 mg', dosage: 'Thrice daily SOS', duration_days: 5 }
    ]
  },
  {
    appointment_id: 4,
    doctor_id: 4,
    doctor_name: 'Dr. Meera Iyer',
    specialty: 'Cardiology',
    room_number: 'F-201',
    consultation_fee: 800,
    start_time: ISODate('2026-12-26T15:00:00Z'),
    status: 'BOOKED',
    reason: 'Preventive ECG and lipid review',
    patient: {
      patient_id: 1,
      name: 'Rahul Verma',
      email: 'rahul.verma@example.in',
      city: 'Bengaluru',
      phones: ['+91-9845011101']
    },
    prescribed_medicines: [
      { medicine_name: 'Atorvastatin', strength: '10 mg', dosage: 'Once after dinner', duration_days: 30 }
    ]
  },
  {
    appointment_id: 5,
    doctor_id: 1,
    doctor_name: 'Dr. Rajesh Kulkarni',
    specialty: 'Orthopedics',
    room_number: 'G-102',
    consultation_fee: 700,
    start_time: ISODate('2026-12-27T11:20:00Z'),
    status: 'BOOKED',
    reason: 'Ankle sprain follow-up review',
    patient: {
      patient_id: 5,
      name: 'Sneha Reddy',
      email: 'sneha.reddy@example.in',
      city: 'Hyderabad',
      phones: ['+91-9849055505']
    },
    prescribed_medicines: []
  },
  {
    // Document #6 intentionally demonstrates MongoDB schema flexibility with extra fields:
    appointment_id: 6,
    doctor_id: 6,
    doctor_name: 'Dr. Arjun Deshmukh',
    specialty: 'ENT',
    room_number: 'F-207',
    consultation_fee: 600,
    start_time: ISODate('2026-12-28T11:20:00Z'),
    status: 'BOOKED',
    reason: 'Recurring morning sinus congestion',
    patient: {
      patient_id: 4,
      name: 'Neha Joshi',
      email: 'neha.joshi@example.in',
      city: 'Mumbai',
      phones: ['+91-9820044404']
    },
    prescribed_medicines: [
      { medicine_name: 'Fluticasone Nasal Spray', strength: '50 mcg', dosage: '2 puffs morning', duration_days: 14 }
    ],
    insurance_provider: 'Star Health Care',     // <-- extra field not present in other docs
    follow_up_notes: 'Bring prior sinus CT scan if available.' // <-- extra field
  }
]);

print('Inserted count:', clinicDb.appointments.countDocuments());

// ------------------------------------------------------------------------------
// Q5(b): find() Queries with SQL Equivalents
// ------------------------------------------------------------------------------

print('\n--- 1. Equality Query (status = "BOOKED") ---');
// SQL Equivalent:
// SELECT * FROM Appointment WHERE status = 'BOOKED';
printjson(clinicDb.appointments.find({ status: 'BOOKED' }).toArray());

print('\n--- 2. Range Query ($gt and $lt on consultation_fee) ---');
// SQL Equivalent:
// SELECT * FROM Appointment a JOIN Doctor d ON a.doctor_id = d.doctor_id
// WHERE d.consultation_fee > 500 AND d.consultation_fee < 800;
printjson(
  clinicDb.appointments.find({
    consultation_fee: { $gt: 500, $lt: 800 }
  }).toArray()
);

print('\n--- 3. Dot Notation Query (embedded patient.city = "Bengaluru") ---');
// SQL Equivalent:
// SELECT a.* FROM Appointment a JOIN Patient p ON a.patient_id = p.patient_id
// WHERE p.city = 'Bengaluru';
printjson(
  clinicDb.appointments.find({
    'patient.city': 'Bengaluru'
  }).toArray()
);

print('\n--- 4. Projection Query (selected fields only, suppress _id) ---');
// SQL Equivalent:
// SELECT doctor_name, p.name AS patient_name, consultation_fee, status
// FROM Appointment a JOIN Patient p ON a.patient_id = p.patient_id;
printjson(
  clinicDb.appointments.find(
    {},
    { _id: 0, appointment_id: 1, doctor_name: 1, 'patient.name': 1, consultation_fee: 1, status: 1 }
  ).toArray()
);

// ------------------------------------------------------------------------------
// Q5(c): updateOne ($set & $push) and deleteOne
// ------------------------------------------------------------------------------

print('\n--- updateOne with $set and $push (appointment_id: 5) ---');
// SQL Equivalent:
// UPDATE Appointment SET status = 'COMPLETED' WHERE appointment_id = 5;
// INSERT INTO PrescriptionItem (...) VALUES (..., 'Paracetamol', ...);
clinicDb.appointments.updateOne(
  { appointment_id: 5 },
  {
    $set: { status: 'COMPLETED', payment_mode: 'UPI' },
    $push: {
      prescribed_medicines: {
        medicine_name: 'Paracetamol',
        strength: '500 mg',
        dosage: 'Twice daily SOS',
        duration_days: 3
      }
    }
  }
);
printjson(clinicDb.appointments.findOne({ appointment_id: 5 }));

print('\n--- deleteOne (remove appointment_id: 6) ---');
// SQL Equivalent:
// DELETE FROM Appointment WHERE appointment_id = 6;
clinicDb.appointments.deleteOne({ appointment_id: 6 });
print('Remaining documents after deleteOne:', clinicDb.appointments.countDocuments());

// ------------------------------------------------------------------------------
// Q5(d): Aggregation Pipeline ($match, $group, $sort)
// ------------------------------------------------------------------------------

print('\n--- Aggregation Pipeline ($match -> $group -> $sort) ---');
// SQL Equivalent:
// SELECT doctor_id, doctor_name,
//        COUNT(*) AS appointment_count,
//        SUM(consultation_fee) AS total_fees
// FROM Appointment
// WHERE status IN ('BOOKED', 'COMPLETED')
// GROUP BY doctor_id, doctor_name
// ORDER BY total_fees DESC, appointment_count DESC;
const summary = clinicDb.appointments.aggregate([
  { $match: { status: { $in: ['BOOKED', 'COMPLETED'] } } },
  {
    $group: {
      _id: '$doctor_id',
      doctor_name: { $first: '$doctor_name' },
      appointment_count: { $sum: 1 },
      total_fees: { $sum: '$consultation_fee' }
    }
  },
  { $sort: { total_fees: -1, appointment_count: -1 } }
]).toArray();

printjson(summary);
