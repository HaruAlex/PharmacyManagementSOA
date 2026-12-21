# Frontend Files Manifest

Generated: 2026-12-22 00:23:54

## Directory Structure

```Folder PATH listing for volume New Volume
Volume serial number is 96E1-3C9B
D:\JAVA\PHARMACYMANAGEMENTSOA\FRONTEND
|   .env
|   .env.example
|   FRONTEND-STRUCTURE.md
|   generate-pages-config.json
|   generate-pages.ps1
|   IMPLEMENTATION-SUMMARY.md
|   index.html
|   index.js
|   package-lock.json
|   package.json
|   PAGES-STATUS.md
|   QUICK-START.md
|   README.md
|   server.js
|   
+---node_modules
|   |   .package-lock.json
|   |   
|   +---.bin
|   |       mime
|   |       mime.cmd
|   |       mime.ps1
|   |       nodemon
|   |       nodemon.cmd
|   |       nodemon.ps1
|   |       nodetouch
|   |       nodetouch.cmd
|   |       nodetouch.ps1
|   |       semver
|   |       semver.cmd
|   |       semver.ps1
|   |       
|   +---accepts
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---agent-base
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---dist
|   |   |   \---src
|   |   |           index.d.ts
|   |   |           index.js
|   |   |           index.js.map
|   |   |           promisify.d.ts
|   |   |           promisify.js
|   |   |           promisify.js.map
|   |   |           
|   |   +---node_modules
|   |   |   +---debug
|   |   |   |   |   LICENSE
|   |   |   |   |   package.json
|   |   |   |   |   README.md
|   |   |   |   |   
|   |   |   |   \---src
|   |   |   |           browser.js
|   |   |   |           common.js
|   |   |   |           index.js
|   |   |   |           node.js
|   |   |   |           
|   |   |   \---ms
|   |   |           index.js
|   |   |           license.md
|   |   |           package.json
|   |   |           readme.md
|   |   |           
|   |   \---src
|   |           index.ts
|   |           promisify.ts
|   |           
|   +---anymatch
|   |       index.d.ts
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---array-flatten
|   |       array-flatten.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---asynckit
|   |   |   bench.js
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   parallel.js
|   |   |   README.md
|   |   |   serial.js
|   |   |   serialOrdered.js
|   |   |   stream.js
|   |   |   
|   |   \---lib
|   |           abort.js
|   |           async.js
|   |           defer.js
|   |           iterate.js
|   |           readable_asynckit.js
|   |           readable_parallel.js
|   |           readable_serial.js
|   |           readable_serial_ordered.js
|   |           state.js
|   |           streamify.js
|   |           terminator.js
|   |           
|   +---axios
|   |   |   CHANGELOG.md
|   |   |   index.d.cts
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   MIGRATION_GUIDE.md
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---dist
|   |   |   |   axios.js
|   |   |   |   axios.min.js
|   |   |   |   axios.min.js.map
|   |   |   |   
|   |   |   +---browser
|   |   |   |       axios.cjs
|   |   |   |       
|   |   |   +---esm
|   |   |   |       axios.js
|   |   |   |       axios.min.js
|   |   |   |       axios.min.js.map
|   |   |   |       
|   |   |   \---node
|   |   |           axios.cjs
|   |   |           
|   |   \---lib
|   |       |   axios.js
|   |       |   utils.js
|   |       |   
|   |       +---adapters
|   |       |       adapters.js
|   |       |       fetch.js
|   |       |       http.js
|   |       |       README.md
|   |       |       xhr.js
|   |       |       
|   |       +---cancel
|   |       |       CanceledError.js
|   |       |       CancelToken.js
|   |       |       isCancel.js
|   |       |       
|   |       +---core
|   |       |       assertParamsAcyclic.js
|   |       |       Axios.js
|   |       |       AxiosError.js
|   |       |       AxiosHeaders.js
|   |       |       buildFullPath.js
|   |       |       createMultipartBody.js
|   |       |       dispatchRequest.js
|   |       |       InterceptorManager.js
|   |       |       mergeConfig.js
|   |       |       methodList.js
|   |       |       README.md
|   |       |       setFormDataHeaders.js
|   |       |       settle.js
|   |       |       transformData.js
|   |       |       
|   |       +---defaults
|   |       |       index.js
|   |       |       transitional.js
|   |       |       
|   |       +---env
|   |       |   |   data.js
|   |       |   |   README.md
|   |       |   |   
|   |       |   \---classes
|   |       |           FormData.js
|   |       |           
|   |       +---helpers
|   |       |       AxiosTransformStream.js
|   |       |       AxiosURLSearchParams.js
|   |       |       bind.js
|   |       |       buildURL.js
|   |       |       callbackify.js
|   |       |       combineURLs.js
|   |       |       composeSignals.js
|   |       |       cookies.js
|   |       |       deprecatedMethod.js
|   |       |       estimateDataURLDecodedBytes.js
|   |       |       formDataToBlob.js
|   |       |       formDataToJSON.js
|   |       |       formDataToStream.js
|   |       |       fromDataURI.js
|   |       |       Http2Sessions.js
|   |       |       HttpStatusCode.js
|   |       |       isAbsoluteURL.js
|   |       |       isAxiosError.js
|   |       |       isURLSameOrigin.js
|   |       |       normalizeURLForProtocolCheck.js
|   |       |       null.js
|   |       |       parseHeaders.js
|   |       |       parseProtocol.js
|   |       |       progressEventReducer.js
|   |       |       readBlob.js
|   |       |       README.md
|   |       |       resolveConfig.js
|   |       |       sanitizeHeaderValue.js
|   |       |       shouldBypassProxy.js
|   |       |       speedometer.js
|   |       |       spread.js
|   |       |       throttle.js
|   |       |       toFormData.js
|   |       |       toURLEncodedForm.js
|   |       |       trackStream.js
|   |       |       validator.js
|   |       |       ZlibHeaderTransformStream.js
|   |       |       
|   |       \---platform
|   |           |   index.js
|   |           |   
|   |           +---browser
|   |           |   |   index.js
|   |           |   |   
|   |           |   \---classes
|   |           |           Blob.js
|   |           |           FormData.js
|   |           |           URLSearchParams.js
|   |           |           
|   |           +---common
|   |           |       utils.js
|   |           |       
|   |           \---node
|   |               |   index.js
|   |               |   
|   |               \---classes
|   |                       Buffer.js
|   |                       FormData.js
|   |                       URLSearchParams.js
|   |                       
|   +---balanced-match
|   |   |   LICENSE.md
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---dist
|   |       +---commonjs
|   |       |       index.d.ts
|   |       |       index.d.ts.map
|   |       |       index.js
|   |       |       index.js.map
|   |       |       package.json
|   |       |       
|   |       \---esm
|   |               index.d.ts
|   |               index.d.ts.map
|   |               index.js
|   |               index.js.map
|   |               package.json
|   |               
|   +---binary-extensions
|   |       binary-extensions.json
|   |       binary-extensions.json.d.ts
|   |       index.d.ts
|   |       index.js
|   |       license
|   |       package.json
|   |       readme.md
|   |       
|   +---body-parser
|   |   |   HISTORY.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |       |   read.js
|   |       |   
|   |       \---types
|   |               json.js
|   |               raw.js
|   |               text.js
|   |               urlencoded.js
|   |               
|   +---brace-expansion
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---dist
|   |       +---commonjs
|   |       |       index.d.ts
|   |       |       index.d.ts.map
|   |       |       index.js
|   |       |       index.js.map
|   |       |       package.json
|   |       |       
|   |       \---esm
|   |               index.d.ts
|   |               index.d.ts.map
|   |               index.js
|   |               index.js.map
|   |               package.json
|   |               
|   +---braces
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |           compile.js
|   |           constants.js
|   |           expand.js
|   |           parse.js
|   |           stringify.js
|   |           utils.js
|   |           
|   +---bytes
|   |       History.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       Readme.md
|   |       
|   +---call-bind-apply-helpers
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   actualApply.d.ts
|   |   |   actualApply.js
|   |   |   applyBind.d.ts
|   |   |   applyBind.js
|   |   |   CHANGELOG.md
|   |   |   functionApply.d.ts
|   |   |   functionApply.js
|   |   |   functionCall.d.ts
|   |   |   functionCall.js
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   reflectApply.d.ts
|   |   |   reflectApply.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---call-bound
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---chokidar
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---lib
|   |   |       constants.js
|   |   |       fsevents-handler.js
|   |   |       nodefs-handler.js
|   |   |       
|   |   \---types
|   |           index.d.ts
|   |           
|   +---combined-stream
|   |   |   License
|   |   |   package.json
|   |   |   Readme.md
|   |   |   yarn.lock
|   |   |   
|   |   \---lib
|   |           combined_stream.js
|   |           
|   +---content-disposition
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---content-type
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---cookie
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       SECURITY.md
|   |       
|   +---cookie-signature
|   |       History.md
|   |       index.js
|   |       package.json
|   |       Readme.md
|   |       
|   +---cors
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |           index.js
|   |           
|   +---debug
|   |   |   .coveralls.yml
|   |   |   .eslintrc
|   |   |   .npmignore
|   |   |   .travis.yml
|   |   |   CHANGELOG.md
|   |   |   component.json
|   |   |   karma.conf.js
|   |   |   LICENSE
|   |   |   Makefile
|   |   |   node.js
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---src
|   |           browser.js
|   |           debug.js
|   |           index.js
|   |           inspector-log.js
|   |           node.js
|   |           
|   +---delayed-stream
|   |   |   .npmignore
|   |   |   License
|   |   |   Makefile
|   |   |   package.json
|   |   |   Readme.md
|   |   |   
|   |   \---lib
|   |           delayed_stream.js
|   |           
|   +---depd
|   |   |   History.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   Readme.md
|   |   |   
|   |   \---lib
|   |       \---browser
|   |               index.js
|   |               
|   +---destroy
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---dotenv
|   |   |   CHANGELOG.md
|   |   |   config.d.ts
|   |   |   config.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README-es.md
|   |   |   README.md
|   |   |   SECURITY.md
|   |   |   
|   |   \---lib
|   |           cli-options.js
|   |           env-options.js
|   |           main.d.ts
|   |           main.js
|   |           
|   +---dunder-proto
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   get.d.ts
|   |   |   get.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   set.d.ts
|   |   |   set.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           get.js
|   |           index.js
|   |           set.js
|   |           
|   +---ee-first
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---encodeurl
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---es-define-property
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---es-errors
|   |   |   .eslintrc
|   |   |   CHANGELOG.md
|   |   |   eval.d.ts
|   |   |   eval.js
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   range.d.ts
|   |   |   range.js
|   |   |   README.md
|   |   |   ref.d.ts
|   |   |   ref.js
|   |   |   syntax.d.ts
|   |   |   syntax.js
|   |   |   tsconfig.json
|   |   |   type.d.ts
|   |   |   type.js
|   |   |   uri.d.ts
|   |   |   uri.js
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---es-object-atoms
|   |   |   .eslintrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   isObject.d.ts
|   |   |   isObject.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   RequireObjectCoercible.d.ts
|   |   |   RequireObjectCoercible.js
|   |   |   ToObject.d.ts
|   |   |   ToObject.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---es-set-tostringtag
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   \---test
|   |           index.js
|   |           
|   +---escape-html
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       Readme.md
|   |       
|   +---etag
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---express
|   |   |   History.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   Readme.md
|   |   |   
|   |   \---lib
|   |       |   application.js
|   |       |   express.js
|   |       |   request.js
|   |       |   response.js
|   |       |   utils.js
|   |       |   view.js
|   |       |   
|   |       +---middleware
|   |       |       init.js
|   |       |       query.js
|   |       |       
|   |       \---router
|   |               index.js
|   |               layer.js
|   |               route.js
|   |               
|   +---fill-range
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---finalhandler
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       SECURITY.md
|   |       
|   +---follow-redirects
|   |       debug.js
|   |       http.js
|   |       https.js
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---form-data
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   License
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |           browser.js
|   |           form_data.js
|   |           populate.js
|   |           
|   +---forwarded
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---fresh
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---function-bind
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   implementation.js
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       SECURITY.md
|   |   |       
|   |   \---test
|   |           .eslintrc
|   |           index.js
|   |           
|   +---get-intrinsic
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           GetIntrinsic.js
|   |           
|   +---get-proto
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   Object.getPrototypeOf.d.ts
|   |   |   Object.getPrototypeOf.js
|   |   |   package.json
|   |   |   README.md
|   |   |   Reflect.getPrototypeOf.d.ts
|   |   |   Reflect.getPrototypeOf.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---glob-parent
|   |       CHANGELOG.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---gopd
|   |   |   .eslintrc
|   |   |   CHANGELOG.md
|   |   |   gOPD.d.ts
|   |   |   gOPD.js
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---has-flag
|   |       index.js
|   |       license
|   |       package.json
|   |       readme.md
|   |       
|   +---has-symbols
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   shams.d.ts
|   |   |   shams.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |       |   index.js
|   |       |   tests.js
|   |       |   
|   |       \---shams
|   |               core-js.js
|   |               get-own-property-symbols.js
|   |               
|   +---has-tostringtag
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   shams.d.ts
|   |   |   shams.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |       |   index.js
|   |       |   tests.js
|   |       |   
|   |       \---shams
|   |               core-js.js
|   |               get-own-property-symbols.js
|   |               
|   +---hasown
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   eslint.config.mjs
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   \---.github
|   |           FUNDING.yml
|   |           
|   +---http-errors
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---https-proxy-agent
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---dist
|   |   |       agent.d.ts
|   |   |       agent.js
|   |   |       agent.js.map
|   |   |       index.d.ts
|   |   |       index.js
|   |   |       index.js.map
|   |   |       parse-proxy-response.d.ts
|   |   |       parse-proxy-response.js
|   |   |       parse-proxy-response.js.map
|   |   |       
|   |   \---node_modules
|   |       +---debug
|   |       |   |   LICENSE
|   |       |   |   package.json
|   |       |   |   README.md
|   |       |   |   
|   |       |   \---src
|   |       |           browser.js
|   |       |           common.js
|   |       |           index.js
|   |       |           node.js
|   |       |           
|   |       \---ms
|   |               index.js
|   |               license.md
|   |               package.json
|   |               readme.md
|   |               
|   +---iconv-lite
|   |   |   Changelog.md
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---encodings
|   |   |   |   dbcs-codec.js
|   |   |   |   dbcs-data.js
|   |   |   |   index.js
|   |   |   |   internal.js
|   |   |   |   sbcs-codec.js
|   |   |   |   sbcs-data-generated.js
|   |   |   |   sbcs-data.js
|   |   |   |   utf16.js
|   |   |   |   utf7.js
|   |   |   |   
|   |   |   \---tables
|   |   |           big5-added.json
|   |   |           cp936.json
|   |   |           cp949.json
|   |   |           cp950.json
|   |   |           eucjp.json
|   |   |           gb18030-ranges.json
|   |   |           gbk-added.json
|   |   |           shiftjis.json
|   |   |           
|   |   \---lib
|   |           bom-handling.js
|   |           extend-node.js
|   |           index.d.ts
|   |           index.js
|   |           streams.js
|   |           
|   +---ignore-by-default
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---inherits
|   |       inherits.js
|   |       inherits_browser.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---ipaddr.js
|   |   |   ipaddr.min.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |           ipaddr.js
|   |           ipaddr.js.d.ts
|   |           
|   +---is-binary-path
|   |       index.d.ts
|   |       index.js
|   |       license
|   |       package.json
|   |       readme.md
|   |       
|   +---is-extglob
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---is-glob
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---is-number
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---math-intrinsics
|   |   |   .eslintrc
|   |   |   abs.d.ts
|   |   |   abs.js
|   |   |   CHANGELOG.md
|   |   |   floor.d.ts
|   |   |   floor.js
|   |   |   isFinite.d.ts
|   |   |   isFinite.js
|   |   |   isInteger.d.ts
|   |   |   isInteger.js
|   |   |   isNaN.d.ts
|   |   |   isNaN.js
|   |   |   isNegativeZero.d.ts
|   |   |   isNegativeZero.js
|   |   |   LICENSE
|   |   |   max.d.ts
|   |   |   max.js
|   |   |   min.d.ts
|   |   |   min.js
|   |   |   mod.d.ts
|   |   |   mod.js
|   |   |   package.json
|   |   |   pow.d.ts
|   |   |   pow.js
|   |   |   README.md
|   |   |   round.d.ts
|   |   |   round.js
|   |   |   sign.d.ts
|   |   |   sign.js
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   +---constants
|   |   |       maxArrayLength.d.ts
|   |   |       maxArrayLength.js
|   |   |       maxSafeInteger.d.ts
|   |   |       maxSafeInteger.js
|   |   |       maxValue.d.ts
|   |   |       maxValue.js
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---media-typer
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---merge-descriptors
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---methods
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---mime
|   |   |   .npmignore
|   |   |   CHANGELOG.md
|   |   |   cli.js
|   |   |   LICENSE
|   |   |   mime.js
|   |   |   package.json
|   |   |   README.md
|   |   |   types.json
|   |   |   
|   |   \---src
|   |           build.js
|   |           test.js
|   |           
|   +---mime-db
|   |       db.json
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---mime-types
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---minimatch
|   |   |   LICENSE.md
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---dist
|   |       +---commonjs
|   |       |       assert-valid-pattern.d.ts
|   |       |       assert-valid-pattern.d.ts.map
|   |       |       assert-valid-pattern.js
|   |       |       assert-valid-pattern.js.map
|   |       |       ast.d.ts
|   |       |       ast.d.ts.map
|   |       |       ast.js
|   |       |       ast.js.map
|   |       |       brace-expressions.d.ts
|   |       |       brace-expressions.d.ts.map
|   |       |       brace-expressions.js
|   |       |       brace-expressions.js.map
|   |       |       escape.d.ts
|   |       |       escape.d.ts.map
|   |       |       escape.js
|   |       |       escape.js.map
|   |       |       index.d.ts
|   |       |       index.d.ts.map
|   |       |       index.js
|   |       |       index.js.map
|   |       |       package.json
|   |       |       unescape.d.ts
|   |       |       unescape.d.ts.map
|   |       |       unescape.js
|   |       |       unescape.js.map
|   |       |       
|   |       \---esm
|   |               assert-valid-pattern.d.ts
|   |               assert-valid-pattern.d.ts.map
|   |               assert-valid-pattern.js
|   |               assert-valid-pattern.js.map
|   |               ast.d.ts
|   |               ast.d.ts.map
|   |               ast.js
|   |               ast.js.map
|   |               brace-expressions.d.ts
|   |               brace-expressions.d.ts.map
|   |               brace-expressions.js
|   |               brace-expressions.js.map
|   |               escape.d.ts
|   |               escape.d.ts.map
|   |               escape.js
|   |               escape.js.map
|   |               index.d.ts
|   |               index.d.ts.map
|   |               index.js
|   |               index.js.map
|   |               package.json
|   |               unescape.d.ts
|   |               unescape.d.ts.map
|   |               unescape.js
|   |               unescape.js.map
|   |               
|   +---ms
|   |       index.js
|   |       license.md
|   |       package.json
|   |       readme.md
|   |       
|   +---negotiator
|   |   |   HISTORY.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |           charset.js
|   |           encoding.js
|   |           language.js
|   |           mediaType.js
|   |           
|   +---nodemon
|   |   |   .prettierrc.json
|   |   |   index.d.ts
|   |   |   jsconfig.json
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---bin
|   |   |       nodemon.js
|   |   |       windows-kill.exe
|   |   |       
|   |   +---doc
|   |   |   \---cli
|   |   |           authors.txt
|   |   |           config.txt
|   |   |           help.txt
|   |   |           logo.txt
|   |   |           options.txt
|   |   |           topics.txt
|   |   |           usage.txt
|   |   |           whoami.txt
|   |   |           
|   |   +---lib
|   |   |   |   index.js
|   |   |   |   nodemon.js
|   |   |   |   spawn.js
|   |   |   |   version.js
|   |   |   |   
|   |   |   +---cli
|   |   |   |       index.js
|   |   |   |       parse.js
|   |   |   |       
|   |   |   +---config
|   |   |   |       command.js
|   |   |   |       defaults.js
|   |   |   |       exec.js
|   |   |   |       index.js
|   |   |   |       load.js
|   |   |   |       
|   |   |   +---help
|   |   |   |       index.js
|   |   |   |       
|   |   |   +---monitor
|   |   |   |       index.js
|   |   |   |       match.js
|   |   |   |       run.js
|   |   |   |       signals.js
|   |   |   |       watch.js
|   |   |   |       
|   |   |   +---rules
|   |   |   |       add.js
|   |   |   |       index.js
|   |   |   |       parse.js
|   |   |   |       
|   |   |   \---utils
|   |   |           bus.js
|   |   |           clone.js
|   |   |           colour.js
|   |   |           index.js
|   |   |           log.js
|   |   |           merge.js
|   |   |           
|   |   \---node_modules
|   |       +---debug
|   |       |   |   LICENSE
|   |       |   |   package.json
|   |       |   |   README.md
|   |       |   |   
|   |       |   \---src
|   |       |           browser.js
|   |       |           common.js
|   |       |           index.js
|   |       |           node.js
|   |       |           
|   |       \---ms
|   |               index.js
|   |               license.md
|   |               package.json
|   |               readme.md
|   |               
|   +---normalize-path
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---object-assign
|   |       index.js
|   |       license
|   |       package.json
|   |       readme.md
|   |       
|   +---object-inspect
|   |   |   CHANGELOG.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package-support.json
|   |   |   package.json
|   |   |   readme.markdown
|   |   |   stringWidth.js
|   |   |   stringWidthRanges.js
|   |   |   util.inspect.js
|   |   |   
|   |   \---.github
|   |           FUNDING.yml
|   |           
|   +---on-finished
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---parseurl
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---path-to-regexp
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       Readme.md
|   |       
|   +---picomatch
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---lib
|   |           constants.js
|   |           parse.js
|   |           picomatch.js
|   |           scan.js
|   |           utils.js
|   |           
|   +---proxy-addr
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---proxy-from-env
|   |       index.cjs
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---pstree.remy
|   |   |   .travis.yml
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---lib
|   |   |       index.js
|   |   |       tree.js
|   |   |       utils.js
|   |   |       
|   |   \---tests
|   |       |   index.test.js
|   |       |   
|   |       \---fixtures
|   |               index.js
|   |               out1
|   |               out2
|   |               
|   +---qs
|   |   |   .editorconfig
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   eslint.config.mjs
|   |   |   LICENSE.md
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       SECURITY.md
|   |   |       THREAT_MODEL.md
|   |   |       
|   |   +---dist
|   |   |       qs.js
|   |   |       
|   |   +---lib
|   |   |       formats.js
|   |   |       index.js
|   |   |       parse.js
|   |   |       stringify.js
|   |   |       utils.js
|   |   |       
|   |   \---test
|   |           empty-keys-cases.js
|   |           parse.js
|   |           stringify.js
|   |           utils.js
|   |           
|   +---range-parser
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---raw-body
|   |       index.d.ts
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---readdirp
|   |       index.d.ts
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---safe-buffer
|   |       index.d.ts
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---safer-buffer
|   |       dangerous.js
|   |       LICENSE
|   |       package.json
|   |       Porting-Buffer.md
|   |       Readme.md
|   |       safer.js
|   |       tests.js
|   |       
|   +---semver
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   preload.js
|   |   |   range.bnf
|   |   |   README.md
|   |   |   
|   |   +---bin
|   |   |       semver.js
|   |   |       
|   |   +---classes
|   |   |       comparator.js
|   |   |       index.js
|   |   |       range.js
|   |   |       semver.js
|   |   |       
|   |   +---functions
|   |   |       clean.js
|   |   |       cmp.js
|   |   |       coerce.js
|   |   |       compare-build.js
|   |   |       compare-loose.js
|   |   |       compare.js
|   |   |       diff.js
|   |   |       eq.js
|   |   |       gt.js
|   |   |       gte.js
|   |   |       inc.js
|   |   |       lt.js
|   |   |       lte.js
|   |   |       major.js
|   |   |       minor.js
|   |   |       neq.js
|   |   |       parse.js
|   |   |       patch.js
|   |   |       prerelease.js
|   |   |       rcompare.js
|   |   |       rsort.js
|   |   |       satisfies.js
|   |   |       sort.js
|   |   |       truncate.js
|   |   |       valid.js
|   |   |       
|   |   +---internal
|   |   |       constants.js
|   |   |       debug.js
|   |   |       identifiers.js
|   |   |       lrucache.js
|   |   |       parse-options.js
|   |   |       re.js
|   |   |       trim-comparator-whitespace.js
|   |   |       
|   |   \---ranges
|   |           gtr.js
|   |           intersects.js
|   |           ltr.js
|   |           max-satisfying.js
|   |           min-satisfying.js
|   |           min-version.js
|   |           outside.js
|   |           simplify.js
|   |           subset.js
|   |           to-comparators.js
|   |           valid.js
|   |           
|   +---send
|   |   |   HISTORY.md
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   SECURITY.md
|   |   |   
|   |   \---node_modules
|   |       \---ms
|   |               index.js
|   |               license.md
|   |               package.json
|   |               readme.md
|   |               
|   +---serve-static
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---setprototypeof
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---test
|   |           index.js
|   |           
|   +---side-channel
|   |   |   .editorconfig
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---side-channel-list
|   |   |   .editorconfig
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   list.d.ts
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---side-channel-map
|   |   |   .editorconfig
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---side-channel-weakmap
|   |   |   .editorconfig
|   |   |   .eslintrc
|   |   |   .nycrc
|   |   |   CHANGELOG.md
|   |   |   index.d.ts
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   tsconfig.json
|   |   |   
|   |   +---.github
|   |   |       FUNDING.yml
|   |   |       
|   |   \---test
|   |           index.js
|   |           
|   +---simple-update-notifier
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---build
|   |   |       index.d.ts
|   |   |       index.js
|   |   |       
|   |   \---src
|   |           borderedText.ts
|   |           cache.spec.ts
|   |           cache.ts
|   |           getDistVersion.spec.ts
|   |           getDistVersion.ts
|   |           hasNewVersion.spec.ts
|   |           hasNewVersion.ts
|   |           index.spec.ts
|   |           index.ts
|   |           isNpmOrYarn.ts
|   |           types.ts
|   |           
|   +---statuses
|   |       codes.json
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---supports-color
|   |       browser.js
|   |       index.js
|   |       license
|   |       package.json
|   |       readme.md
|   |       
|   +---to-regex-range
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---toidentifier
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---touch
|   |   |   index.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   \---bin
|   |           nodetouch.js
|   |           
|   +---type-is
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---undefsafe
|   |   |   .jscsrc
|   |   |   .jshintrc
|   |   |   .travis.yml
|   |   |   example.js
|   |   |   LICENSE
|   |   |   package.json
|   |   |   README.md
|   |   |   
|   |   +---.github
|   |   |   \---workflows
|   |   |           release.yml
|   |   |           
|   |   \---lib
|   |           undefsafe.js
|   |           
|   +---unpipe
|   |       HISTORY.md
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   +---utils-merge
|   |       .npmignore
|   |       index.js
|   |       LICENSE
|   |       package.json
|   |       README.md
|   |       
|   \---vary
|           HISTORY.md
|           index.js
|           LICENSE
|           package.json
|           README.md
|           
+---public
|   |   .gitkeep
|   |   index.html
|   |   
|   \---images
|           .gitkeep
|           
\---src
    |   README.md
    |   
    +---assets
    |   |   .gitkeep
    |   |   
    |   +---icons
    |   |       .gitkeep
    |   |       
    |   \---images
    |           .gitkeep
    |           
    +---components
    |       .gitkeep
    |       DataTable.js
    |       FormBuilder.js
    |       
    +---layouts
    |       MainLayout.js
    |       
    +---pages
    |   +---admin
    |   |       audit-logs-list.html
    |   |       roles-list.html
    |   |       users-list.html
    |   |       
    |   +---auth
    |   |       change-password.html
    |   |       profile.html
    |   |       
    |   +---catalog
    |   |       branches-list.html
    |   |       customers-list.html
    |   |       drugs-form.html
    |   |       drugs-list.html
    |   |       suppliers-form.html
    |   |       suppliers-list.html
    |   |       
    |   +---dashboard
    |   |       index.html
    |   |       
    |   +---inventory
    |   |       .gitkeep
    |   |       lots-list.html
    |   |       stock-list.html
    |   |       stocktakes-list.html
    |   |       transfers-list.html
    |   |       
    |   +---login
    |   |       .gitkeep
    |   |       
    |   +---medicines
    |   |       .gitkeep
    |   |       
    |   +---purchase
    |   |       orders-list.html
    |   |       receipts-list.html
    |   |       
    |   +---purchases
    |   |       .gitkeep
    |   |       
    |   +---reports
    |   |       .gitkeep
    |   |       revenue.html
    |   |       
    |   +---sales
    |   |       .gitkeep
    |   |       invoice-detail.html
    |   |       invoices-list.html
    |   |       pos.html
    |   |       shifts-open.html
    |   |       
    |   \---suppliers
    |           .gitkeep
    |           
    +---routes
    |       .gitkeep
    |       
    +---services
    |       .gitkeep
    |       api.js
    |       
    +---styles
    |       .gitkeep
    |       main.css
    |       
    +---templates
    |       list-page-template.html
    |       
    \---utils
            .gitkeep
            auth.js
            config.js
            utils.js
            

```

## File Listing by Category

### HTML Pages (26 files)
```
D:\Java\PharmacyManagementSOA\frontend\index.html
D:\Java\PharmacyManagementSOA\frontend\public\index.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\admin\audit-logs-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\admin\roles-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\admin\users-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\auth\change-password.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\auth\profile.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\catalog\branches-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\catalog\customers-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\catalog\drugs-form.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\catalog\drugs-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\catalog\suppliers-form.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\catalog\suppliers-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\dashboard\index.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\inventory\lots-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\inventory\stock-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\inventory\stocktakes-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\inventory\transfers-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\purchase\orders-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\purchase\receipts-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\reports\revenue.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\sales\invoice-detail.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\sales\invoices-list.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\sales\pos.html
D:\Java\PharmacyManagementSOA\frontend\src\pages\sales\shifts-open.html
D:\Java\PharmacyManagementSOA\frontend\src\templates\list-page-template.html

```

### JavaScript Modules (465 files)
```
D:\Java\PharmacyManagementSOA\frontend\index.js
D:\Java\PharmacyManagementSOA\frontend\server.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\ipaddr.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\accepts\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\dist\src\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\dist\src\promisify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\debug\src\browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\debug\src\common.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\debug\src\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\debug\src\node.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\ms\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\anymatch\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\array-flatten\array-flatten.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\bench.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\parallel.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\serial.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\serialOrdered.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\stream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\abort.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\async.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\defer.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\iterate.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\readable_asynckit.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\readable_parallel.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\readable_serial.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\readable_serial_ordered.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\state.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\streamify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\lib\terminator.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\dist\axios.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\dist\axios.min.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\dist\esm\axios.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\dist\esm\axios.min.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\axios.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\adapters\adapters.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\adapters\fetch.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\adapters\http.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\adapters\xhr.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\cancel\CanceledError.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\cancel\CancelToken.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\cancel\isCancel.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\assertParamsAcyclic.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\Axios.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\AxiosError.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\AxiosHeaders.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\buildFullPath.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\createMultipartBody.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\dispatchRequest.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\InterceptorManager.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\mergeConfig.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\methodList.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\setFormDataHeaders.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\settle.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\transformData.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\defaults\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\defaults\transitional.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\env\data.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\env\classes\FormData.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\AxiosTransformStream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\AxiosURLSearchParams.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\bind.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\buildURL.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\callbackify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\combineURLs.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\composeSignals.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\cookies.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\deprecatedMethod.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\estimateDataURLDecodedBytes.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\formDataToBlob.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\formDataToJSON.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\formDataToStream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\fromDataURI.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\Http2Sessions.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\HttpStatusCode.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\isAbsoluteURL.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\isAxiosError.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\isURLSameOrigin.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\normalizeURLForProtocolCheck.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\null.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\parseHeaders.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\parseProtocol.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\progressEventReducer.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\readBlob.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\resolveConfig.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\sanitizeHeaderValue.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\shouldBypassProxy.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\speedometer.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\spread.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\throttle.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\toFormData.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\toURLEncodedForm.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\trackStream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\validator.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\ZlibHeaderTransformStream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\browser\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\browser\classes\Blob.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\browser\classes\FormData.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\browser\classes\URLSearchParams.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\common\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\node\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\node\classes\Buffer.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\node\classes\FormData.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\platform\node\classes\URLSearchParams.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\dist\commonjs\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\dist\esm\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\binary-extensions\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\lib\read.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\lib\types\json.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\lib\types\raw.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\lib\types\text.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\lib\types\urlencoded.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\brace-expansion\dist\commonjs\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\brace-expansion\dist\esm\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\lib\compile.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\lib\constants.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\lib\expand.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\lib\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\lib\stringify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\lib\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\bytes\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\actualApply.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\applyBind.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\functionApply.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\functionCall.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\reflectApply.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bound\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bound\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\chokidar\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\chokidar\lib\constants.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\chokidar\lib\fsevents-handler.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\chokidar\lib\nodefs-handler.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\combined-stream\lib\combined_stream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-disposition\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-type\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie-signature\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\cors\lib\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\karma.conf.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\node.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\src\browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\src\debug.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\src\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\src\inspector-log.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\src\node.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\delayed-stream\lib\delayed_stream.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\depd\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\depd\lib\browser\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\destroy\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\config.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\lib\cli-options.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\lib\env-options.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\lib\main.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\get.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\set.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\test\get.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\test\set.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\ee-first\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\encodeurl\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-define-property\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-define-property\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\eval.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\range.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\ref.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\syntax.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\type.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\uri.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\isObject.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\RequireObjectCoercible.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\ToObject.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-set-tostringtag\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-set-tostringtag\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\escape-html\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\etag\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\application.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\express.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\request.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\response.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\view.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\middleware\init.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\middleware\query.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\router\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\router\layer.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\lib\router\route.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\fill-range\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\finalhandler\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\follow-redirects\debug.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\follow-redirects\http.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\follow-redirects\https.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\follow-redirects\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\form-data\lib\browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\form-data\lib\form_data.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\form-data\lib\populate.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\forwarded\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\fresh\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\implementation.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-intrinsic\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-intrinsic\test\GetIntrinsic.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\Object.getPrototypeOf.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\Reflect.getPrototypeOf.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\glob-parent\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\gOPD.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-flag\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\shams.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\test\tests.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\test\shams\core-js.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\test\shams\get-own-property-symbols.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\shams.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\test\tests.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\test\shams\core-js.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\test\shams\get-own-property-symbols.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\hasown\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\http-errors\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\dist\agent.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\dist\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\dist\parse-proxy-response.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\debug\src\browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\debug\src\common.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\debug\src\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\debug\src\node.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\ms\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\dbcs-codec.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\dbcs-data.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\internal.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\sbcs-codec.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\sbcs-data-generated.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\sbcs-data.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\utf16.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\utf7.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\lib\bom-handling.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\lib\extend-node.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\lib\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\lib\streams.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\ignore-by-default\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\inherits\inherits.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\inherits\inherits_browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\ipaddr.js\ipaddr.min.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\ipaddr.js\lib\ipaddr.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-binary-path\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-extglob\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-glob\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-number\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\abs.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\floor.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\isFinite.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\isInteger.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\isNaN.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\isNegativeZero.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\max.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\min.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\mod.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\pow.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\round.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\sign.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\constants\maxArrayLength.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\constants\maxSafeInteger.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\constants\maxValue.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\media-typer\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\merge-descriptors\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\methods\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\cli.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\mime.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\src\build.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\src\test.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-db\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-types\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\assert-valid-pattern.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\ast.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\brace-expressions.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\escape.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\unescape.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\assert-valid-pattern.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\ast.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\brace-expressions.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\escape.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\unescape.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\ms\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\lib\charset.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\lib\encoding.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\lib\language.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\lib\mediaType.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\bin\nodemon.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\nodemon.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\spawn.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\version.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\cli\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\cli\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\config\command.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\config\defaults.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\config\exec.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\config\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\config\load.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\help\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\monitor\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\monitor\match.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\monitor\run.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\monitor\signals.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\monitor\watch.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\rules\add.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\rules\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\rules\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\utils\bus.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\utils\clone.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\utils\colour.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\utils\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\utils\log.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\lib\utils\merge.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\debug\src\browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\debug\src\common.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\debug\src\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\debug\src\node.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\ms\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\normalize-path\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-assign\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\stringWidth.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\stringWidthRanges.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\util.inspect.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\on-finished\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\parseurl\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\path-to-regexp\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\lib\constants.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\lib\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\lib\picomatch.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\lib\scan.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\lib\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-addr\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-from-env\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\lib\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\lib\tree.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\lib\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\tests\index.test.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\tests\fixtures\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\dist\qs.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\lib\formats.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\lib\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\lib\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\lib\stringify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\lib\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\test\empty-keys-cases.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\test\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\test\stringify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\test\utils.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\range-parser\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\raw-body\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\readdirp\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\safe-buffer\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\safer-buffer\dangerous.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\safer-buffer\safer.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\safer-buffer\tests.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\preload.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\bin\semver.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\classes\comparator.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\classes\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\classes\range.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\classes\semver.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\clean.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\cmp.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\coerce.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\compare-build.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\compare-loose.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\compare.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\diff.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\eq.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\gt.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\gte.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\inc.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\lt.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\lte.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\major.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\minor.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\neq.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\parse.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\patch.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\prerelease.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\rcompare.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\rsort.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\satisfies.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\sort.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\truncate.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\functions\valid.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\constants.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\debug.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\identifiers.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\lrucache.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\parse-options.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\re.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\internal\trim-comparator-whitespace.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\gtr.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\intersects.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\ltr.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\max-satisfying.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\min-satisfying.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\min-version.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\outside.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\simplify.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\subset.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\to-comparators.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\ranges\valid.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\node_modules\ms\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\serve-static\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\setprototypeof\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\setprototypeof\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-list\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-list\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-map\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-map\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-weakmap\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-weakmap\test\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\simple-update-notifier\build\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\statuses\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\supports-color\browser.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\supports-color\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\to-regex-range\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\toidentifier\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\touch\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\touch\bin\nodetouch.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\type-is\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\undefsafe\example.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\undefsafe\lib\undefsafe.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\unpipe\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\utils-merge\index.js
D:\Java\PharmacyManagementSOA\frontend\node_modules\vary\index.js
D:\Java\PharmacyManagementSOA\frontend\src\components\DataTable.js
D:\Java\PharmacyManagementSOA\frontend\src\components\FormBuilder.js
D:\Java\PharmacyManagementSOA\frontend\src\layouts\MainLayout.js
D:\Java\PharmacyManagementSOA\frontend\src\services\api.js
D:\Java\PharmacyManagementSOA\frontend\src\utils\auth.js
D:\Java\PharmacyManagementSOA\frontend\src\utils\config.js
D:\Java\PharmacyManagementSOA\frontend\src\utils\utils.js

```

### CSS Files ( files)
```
D:\Java\PharmacyManagementSOA\frontend\src\styles\main.css

```

### Documentation (198 files)
```
D:\Java\PharmacyManagementSOA\frontend\FRONTEND-STRUCTURE.md
D:\Java\PharmacyManagementSOA\frontend\IMPLEMENTATION-SUMMARY.md
D:\Java\PharmacyManagementSOA\frontend\PAGES-STATUS.md
D:\Java\PharmacyManagementSOA\frontend\QUICK-START.md
D:\Java\PharmacyManagementSOA\frontend\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\accepts\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\accepts\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\debug\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\ms\license.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\ms\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\anymatch\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\array-flatten\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\MIGRATION_GUIDE.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\adapters\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\core\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\env\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\lib\helpers\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\LICENSE.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\binary-extensions\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\brace-expansion\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\bytes\History.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\bytes\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bound\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bound\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\chokidar\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\combined-stream\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-disposition\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-disposition\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-type\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-type\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie\SECURITY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie-signature\History.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie-signature\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\cors\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\delayed-stream\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\depd\History.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\depd\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\destroy\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\README-es.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\SECURITY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\ee-first\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\encodeurl\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-define-property\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-define-property\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-set-tostringtag\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-set-tostringtag\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\escape-html\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\etag\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\etag\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\History.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\fill-range\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\finalhandler\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\finalhandler\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\finalhandler\SECURITY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\follow-redirects\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\form-data\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\form-data\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\forwarded\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\forwarded\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\fresh\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\fresh\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\.github\SECURITY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-intrinsic\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-intrinsic\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\glob-parent\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\glob-parent\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-flag\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\hasown\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\hasown\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\http-errors\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\http-errors\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\debug\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\ms\license.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\ms\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\Changelog.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\ignore-by-default\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\inherits\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\ipaddr.js\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-binary-path\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-extglob\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-glob\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-number\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\media-typer\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\media-typer\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\merge-descriptors\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\merge-descriptors\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\methods\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\methods\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-db\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-db\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-types\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-types\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\LICENSE.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\ms\license.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\ms\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\debug\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\ms\license.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\ms\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\normalize-path\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-assign\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\on-finished\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\parseurl\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\parseurl\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\path-to-regexp\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-addr\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-addr\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-from-env\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\LICENSE.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\.github\SECURITY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\.github\THREAT_MODEL.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\range-parser\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\range-parser\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\raw-body\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\readdirp\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\safe-buffer\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\safer-buffer\Porting-Buffer.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\safer-buffer\Readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\SECURITY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\node_modules\ms\license.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\node_modules\ms\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\serve-static\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\serve-static\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\setprototypeof\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-list\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-list\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-map\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-map\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-weakmap\CHANGELOG.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-weakmap\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\simple-update-notifier\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\statuses\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\statuses\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\supports-color\readme.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\to-regex-range\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\toidentifier\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\toidentifier\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\touch\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\type-is\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\type-is\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\undefsafe\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\unpipe\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\unpipe\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\utils-merge\README.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\vary\HISTORY.md
D:\Java\PharmacyManagementSOA\frontend\node_modules\vary\README.md
D:\Java\PharmacyManagementSOA\frontend\src\README.md

```

### Configuration (157 files)
```
D:\Java\PharmacyManagementSOA\frontend\generate-pages-config.json
D:\Java\PharmacyManagementSOA\frontend\package-lock.json
D:\Java\PharmacyManagementSOA\frontend\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\.package-lock.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\accepts\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\debug\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\agent-base\node_modules\ms\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\anymatch\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\array-flatten\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\asynckit\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\axios\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\dist\commonjs\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\balanced-match\dist\esm\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\binary-extensions\binary-extensions.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\binary-extensions\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\body-parser\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\brace-expansion\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\brace-expansion\dist\commonjs\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\brace-expansion\dist\esm\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\braces\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\bytes\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bind-apply-helpers\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bound\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\call-bound\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\chokidar\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\combined-stream\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-disposition\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\content-type\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\cookie-signature\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\cors\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\component.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\debug\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\delayed-stream\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\depd\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\destroy\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\dotenv\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\dunder-proto\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\ee-first\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\encodeurl\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-define-property\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-define-property\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-errors\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-object-atoms\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-set-tostringtag\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\es-set-tostringtag\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\escape-html\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\etag\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\express\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\fill-range\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\finalhandler\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\follow-redirects\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\form-data\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\forwarded\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\fresh\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\function-bind\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-intrinsic\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\get-proto\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\glob-parent\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\gopd\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-flag\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-symbols\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\has-tostringtag\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\hasown\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\hasown\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\http-errors\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\debug\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\https-proxy-agent\node_modules\ms\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\big5-added.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\cp936.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\cp949.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\cp950.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\eucjp.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\gb18030-ranges.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\gbk-added.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\iconv-lite\encodings\tables\shiftjis.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\ignore-by-default\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\inherits\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\ipaddr.js\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-binary-path\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-extglob\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-glob\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\is-number\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\math-intrinsics\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\media-typer\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\merge-descriptors\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\methods\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime\types.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-db\db.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-db\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\mime-types\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\commonjs\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\minimatch\dist\esm\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\ms\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\negotiator\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\.prettierrc.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\jsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\debug\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\nodemon\node_modules\ms\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\normalize-path\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-assign\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\package-support.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\object-inspect\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\on-finished\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\parseurl\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\path-to-regexp\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\picomatch\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-addr\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\proxy-from-env\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\pstree.remy\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\qs\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\range-parser\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\raw-body\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\readdirp\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\safe-buffer\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\safer-buffer\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\semver\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\send\node_modules\ms\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\serve-static\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\setprototypeof\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-list\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-list\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-map\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-map\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-weakmap\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\side-channel-weakmap\tsconfig.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\simple-update-notifier\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\statuses\codes.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\statuses\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\supports-color\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\to-regex-range\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\toidentifier\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\touch\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\type-is\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\undefsafe\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\unpipe\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\utils-merge\package.json
D:\Java\PharmacyManagementSOA\frontend\node_modules\vary\package.json

```

### Scripts (5 files)
```
D:\Java\PharmacyManagementSOA\frontend\generate-pages.ps1
D:\Java\PharmacyManagementSOA\frontend\node_modules\.bin\mime.ps1
D:\Java\PharmacyManagementSOA\frontend\node_modules\.bin\nodemon.ps1
D:\Java\PharmacyManagementSOA\frontend\node_modules\.bin\nodetouch.ps1
D:\Java\PharmacyManagementSOA\frontend\node_modules\.bin\semver.ps1

```

## Summary Statistics

- **Total HTML Pages:** 26
- **Total JavaScript:** 465
- **Total CSS:** 
- **Total Documentation:** 198
- **Total Config:** 157
- **Total Scripts:** 5
- **Grand Total:** 851 files

## File Sizes

- **HTML Total:** 271.99 KB
- **JavaScript Total:** 2577.59 KB
- **CSS Total:** 6.18 KB
- **Documentation Total:** 1534.69 KB

---
*Auto-generated manifest*
