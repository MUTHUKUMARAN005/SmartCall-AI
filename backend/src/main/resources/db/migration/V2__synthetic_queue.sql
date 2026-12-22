-- PostgreSQL now() is constant throughout this migration transaction.
insert into lead (id,name,masked_phone,amount_inr,source,status,interest,opted_out,follow_up_at,last_contact_at)
select id, name, '******' || (3100 + id), amount, source, status, interest, blocked,
       date_trunc('minute',now()) + minutes * interval '1 minute',
       case when status <> 'NEW' then now() - interval '1 day' end
from (values
    (1, 'Anu Rao', 350000, 'Website', 'CALL_BACK', 'WARM', false, -90),
    (2, 'Rohan Mehta', 180000, 'Referral', 'CALL_BACK', null, false, -30),
    (3, 'Neha Shah', 525000, 'Branch', 'CALL_BACK', 'HOT', false, 1440),
    (4, 'Arjun Sen', 250000, 'Partner', 'ANSWERED', null, true, null),
    (5, 'Meera Iyer', 75000, 'Website', 'NOT_INTERESTED', 'COLD', false, null),
    (6, 'Kabir Das', 420000, 'Referral', 'ANSWERED', 'HOT', false, null),
    (7, 'Diya Jain', 160000, 'Branch', 'ANSWERED', 'WARM', false, null),
    (8, 'Vikram Kapoor', 800000, 'Partner', 'NO_ANSWER', 'HOT', false, null),
    (9, 'Asha Menon', 95000, 'Website', 'ANSWERED', 'COLD', false, null),
    (10, 'Dev Nair', 350000, 'Referral', 'NEW', null, false, null),
    (11, 'Ira Bose', 180000, 'Branch', 'NEW', null, false, null),
    (12, 'Tara Roy', 525000, 'Partner', 'NEW', null, false, null),
    (13, 'Kunal Bhat', 250000, 'Website', 'NEW', null, false, null),
    (14, 'Sara Ali', 75000, 'Referral', 'NEW', null, false, null),
    (15, 'Maya Gill', 420000, 'Branch', 'NEW', null, false, null),
    (16, 'Nitin Suri', 160000, 'Partner', 'NEW', null, false, null),
    (17, 'Zoya Khan', 800000, 'Website', 'NEW', null, false, null),
    (18, 'Ravi Kumar', 95000, 'Referral', 'NEW', null, false, null),
    (19, 'Pooja Joshi', 350000, 'Branch', 'NEW', null, false, null),
    (20, 'Vivek Singh', 180000, 'Partner', 'NEW', null, false, null),
    (21, 'Priya Patel', 525000, 'Website', 'NEW', null, false, null),
    (22, 'Aman Gupta', 250000, 'Referral', 'NEW', null, false, null),
    (23, 'Nisha Verma', 75000, 'Branch', 'NEW', null, false, null),
    (24, 'Leela Paul', 420000, 'Partner', 'NEW', null, false, null),
    (25, 'Jai Reddy', 160000, 'Website', 'NEW', null, false, null),
    (26, 'Mohan Rao', 800000, 'Referral', 'NEW', null, false, null),
    (27, 'Kavya Raj', 95000, 'Branch', 'NEW', null, false, null),
    (28, 'Simran Kaur', 350000, 'Partner', 'NEW', null, false, null),
    (29, 'Arun Nanda', 180000, 'Website', 'NEW', null, false, null),
    (30, 'Naina Jain', 525000, 'Referral', 'NEW', null, false, null),
    (31, 'Farah Mir', 250000, 'Branch', 'NEW', null, false, null),
    (32, 'Tejas Shah', 75000, 'Partner', 'NEW', null, false, null)
) as seed(id,name,amount,source,status,interest,blocked,minutes);

insert into call_log (lead_id,request_id,outcome,raw_notes,interest,follow_up_at,opted_out,called_at)
select id,gen_random_uuid(),status,
       case when opted_out then 'Requested no more calls.'
            when status = 'CALL_BACK' then 'Asked for a callback.'
            when status = 'NO_ANSWER' then 'No response.'
            when status = 'NOT_INTERESTED' then 'Declined further discussion.'
            else 'Discussed repayment options.' end,
       interest,follow_up_at,opted_out,last_contact_at
from lead where id between 1 and 9;
insert into call_log (lead_id,request_id,outcome,raw_notes,opted_out,called_at)
values (1,gen_random_uuid(),'NO_ANSWER','First attempt went unanswered.',false,now() - interval '2 days');
