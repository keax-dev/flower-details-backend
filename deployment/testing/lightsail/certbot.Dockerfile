FROM certbot/certbot@sha256:c5698da859429ccee0fcc299a8000368198222d1f9e789ab6e388b491e8ce06d AS patched
RUN apk upgrade --no-cache \
    && python -m pip install --no-cache-dir --upgrade \
       msgpack==1.2.3 setuptools==84.2.1 urllib3==2.8.0 \
    && python -m pip check \
    # Package installers are not needed for certificate renewal. Removing pip also
    # removes its embedded SBOM describing obsolete, uninstalled dependencies.
    && python -m pip uninstall -y uv \
    && python -m pip uninstall -y pip \
    && certbot --version

# Do not retain obsolete package files in the distributed image's base layers.
FROM scratch
COPY --from=patched / /
ENV PATH=/usr/local/bin:/usr/local/sbin:/usr/sbin:/usr/bin:/sbin:/bin LANG=C.UTF-8 PYTHON_VERSION=3.14.10
WORKDIR /opt/certbot
VOLUME ["/etc/letsencrypt", "/var/lib/letsencrypt"]
ENTRYPOINT ["certbot"]
