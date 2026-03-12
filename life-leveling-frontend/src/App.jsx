import Dashboard from "./pages/Dashboard"
import AttributeTest from "./pages/AttributeTest"

function App() {

    const devMode = false

    if (devMode) {
        return <AttributeTest />
    }

    return <Dashboard />
}

export default App