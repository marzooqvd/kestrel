#!/bin/sh
# Public-read bucket so avatar and product image URLs work straight from the browser.
awslocal s3 mb s3://shop-media
awslocal s3api put-bucket-policy --bucket shop-media --policy '{"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":"*","Action":"s3:GetObject","Resource":"arn:aws:s3:::shop-media/public/*"}]}'
awslocal s3api put-bucket-cors --bucket shop-media --cors-configuration '{"CORSRules":[{"AllowedOrigins":["*"],"AllowedMethods":["GET","PUT"],"AllowedHeaders":["*"]}]}'
