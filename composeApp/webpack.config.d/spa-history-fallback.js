config.devServer = config.devServer || {};
config.devServer.historyApiFallback = {
  rewrites: [
    { from: /^\/(?:api|media)\//, to: (context) => context.parsedUrl.pathname },
    { from: /./, to: "/index.html" },
  ],
};
