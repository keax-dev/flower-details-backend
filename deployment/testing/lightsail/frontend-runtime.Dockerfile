# Reuse the previously built, tested Angular assets on the small VPS.
# The main frontend Dockerfile also applies the same Alpine security updates.
FROM flower-details-frontend:testing-0b45aaf-nginx1307 AS compiled
FROM flower-details-nginx:testing-20261122
COPY deployment/nginx.docker.conf /etc/nginx/nginx.conf
COPY deployment/api-proxy.conf /etc/nginx/api-proxy.conf
COPY --from=compiled /usr/share/nginx/html /usr/share/nginx/html
USER nginx
EXPOSE 8081
ENTRYPOINT ["nginx", "-g", "daemon off;"]
