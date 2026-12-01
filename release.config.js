var prepareCmd = `
# Replace only the version: the rest of gradle.properties (e.g., the daemon memory) must survive the release
{ grep -v '^version=' gradle.properties; echo version=\${nextRelease.version}; } > gradle.properties.new
mv gradle.properties.new gradle.properties
echo VERSION="\${nextRelease.version}" > .env
echo PROJECT_NAME=$(grep -Po 'rootProject\\s*\\.\\s*name\\s*=\\s*"\\K[\\w-]+(?=")' settings.gradle.kts) >> .env
`
var publishCmd = `
git add gradle.properties .env
git commit -m "chore(release): update gradle.properties .env versions to \${nextRelease.version} [skip ci]"
git push
`
var config = require('semantic-release-preconfigured-conventional-commits');
config.plugins.push(
    ["@semantic-release/exec", {
        "prepareCmd": prepareCmd,
        "publishCmd": publishCmd,
    }],
    "@semantic-release/github",
    "@semantic-release/git",
)
module.exports = config
