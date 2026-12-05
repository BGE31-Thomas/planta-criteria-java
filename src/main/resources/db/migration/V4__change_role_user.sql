UPDATE users
SET roles = '["SUPER_ADMIN"]'::json
WHERE email = 'tpjarles@gmail.com';