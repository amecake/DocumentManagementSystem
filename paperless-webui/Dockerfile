FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY . /usr/share/nginx/html
# the nginx config belongs into /etc/nginx, not into the public web root
RUN rm /usr/share/nginx/html/nginx.conf
EXPOSE 80
