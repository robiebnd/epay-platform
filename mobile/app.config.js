const appJson = require("./app.json");

/**
 * Keep native app configuration in app.json and inject the real EAS project
 * ID at build time. Set EXPO_PUBLIC_EAS_PROJECT_ID after linking this app
 * with `eas init`; never use a made-up project ID.
 */
module.exports = ({ config }) => {
  const base = config || appJson.expo;
  const projectId = process.env.EXPO_PUBLIC_EAS_PROJECT_ID || base.extra?.eas?.projectId;

  return {
    ...base,
    extra: {
      ...base.extra,
      ...(projectId
        ? {
            eas: {
              ...base.extra?.eas,
              projectId,
            },
          }
        : {}),
    },
  };
};
